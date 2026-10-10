// Needs Vault, an economy and a permission plugin, so it is not a *.test.ts:
//   E2E_ECONOMY=1 e2e/run.sh economy.ts
import {
  sleep, log, randomName, serverCommand, plainText, itemLore, title, slotNamed, connect, chatSince, say, nextWindow,
  closeWindow, runCommandForWindow, clickNamed, answerPrompt, inventoryCounts, counts, createReport, runScenario,
  type Window,
} from './lib/bot.ts'
import { Vec3 } from 'vec3'

const username = randomName()
const shopKit = randomName('e2eshop', 3)
const linkKit = shopKit + 'l'
const blockAt = new Vec3(400, 100, 400)
const bot = connect(username)
const report = createReport()

async function balance(): Promise<string> {
  const reply = await say(bot, '/balance', 700)
  return reply.match(/\$[\d,.]+/)?.[0] ?? reply
}

async function setUpAsAdmin(): Promise<void> {
  serverCommand('difficulty peaceful')
  serverCommand(`op ${username}`)
  serverCommand(`minecraft:clear ${username}`)
  serverCommand(`minecraft:give ${username} diamond 1`)
  await sleep(800)
  await say(bot, `/kitadmin createkit ${shopKit}`)
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${shopKit}`)
  const diamond = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'diamond')
  await bot.clickWindow(diamond, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(300)
  const { reply: money } = await answerPrompt(bot, /Add Economy/, '25')
  report.check('Add Economy adds a money reward', /has been added/.test(money), money)
  await clickNamed(bot, /Selling Options/)
  const { reply: price } = await answerPrompt(bot, /Set kit price/, '100')
  log('price answer:', price || '(no message)')
  const priceLore = itemLore(bot.currentWindow?.slots[slotNamed(bot.currentWindow!, /Set kit price/)]).join(' | ')
  report.check('a price can be set once an economy is installed', /100/.test(priceLore), priceLore)
  await closeWindow(bot)

  await say(bot, `/kitadmin createkit ${linkKit}`)
  await runCommandForWindow(bot, `/kitadmin edit ${linkKit}`)
  await clickNamed(bot, /Selling Options/)
  await answerPrompt(bot, /Set kit link/, 'https://example.com/store')
  await closeWindow(bot)

  serverCommand('forceload add 395 395 405 405')
  serverCommand('fill 395 99 395 405 99 405 stone')
  await sleep(800)
  serverCommand(`minecraft:tp ${username} 398.5 100 400.5 -90 0`)
  serverCommand(`minecraft:gamemode survival ${username}`)
  await sleep(2500)
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} chest`)
  await sleep(600)
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  await sleep(400)
  await say(bot, `/kitadmin set ${shopKit}`)
  for (let i = 0; i < 2; i++) {
    bot.setControlState('sneak', true)
    await sleep(300)
    const opened = nextWindow(bot, 2000)
    await bot.activateBlock(bot.blockAt(blockAt)!)
    await opened
    bot.setControlState('sneak', false)
    await clickNamed(bot, /Switch kit type/)
    await closeWindow(bot)
  }

  serverCommand(`deop ${username}`)
  serverCommand(`minecraft:clear ${username}`)
  serverCommand(`lp user ${username} permission set ultimatekits.buy.${shopKit} true`)
  serverCommand(`lp user ${username} permission set ultimatekits.buy.${linkKit} true`)
  serverCommand(`lp user ${username} permission set essentials.balance true`)
  serverCommand(`eco set ${username} 150`)
  await sleep(1500)
}

async function selectorShowsThePrice(): Promise<number> {
  const selector = await runCommandForWindow(bot, '/kit')
  const slot = slotNamed(selector, new RegExp(shopKit, 'i'))
  const lore = itemLore(selector.slots[slot]).join(' | ')
  report.check('the selector shows the price to a player who must buy', /costs \$100/.test(lore), lore)
  return slot
}

async function confirmMenu(): Promise<Window | null> {
  const slot = await selectorShowsThePrice()
  const opened = nextWindow(bot, 2000)
  await bot.clickWindow(slot, 1, 0)
  return opened
}

async function noCancelsThePurchase(): Promise<void> {
  const before = await balance()
  const confirm = await confirmMenu()
  report.check('right-click opens the confirm menu', /Buy for \$100/.test(title(confirm)), title(confirm))
  if (!confirm) return
  const mark = bot.chatLog.length
  await clickNamed(bot, /^No$/)
  await sleep(800)
  report.check('No cancels the purchase', /Purchase cancelled/.test(chatSince(bot, mark)), chatSince(bot, mark))
  report.check('No takes no money and gives nothing', (await balance()) === before && !inventoryCounts(bot).diamond, `${before} -> ${await balance()} / ${counts(bot)}`)
  await closeWindow(bot)
}

async function yesBuysTheKit(): Promise<void> {
  const confirm = await confirmMenu()
  if (!confirm) return
  const mark = bot.chatLog.length
  await clickNamed(bot, /^Yes$/)
  await sleep(1200)
  const chat = chatSince(bot, mark)
  report.check('Yes buys the kit', /purchased kit/.test(chat) && inventoryCounts(bot).diamond === 1, `${chat} / ${counts(bot)}`)
  report.check('the money reward is announced', /received \$25/.test(chat), chat)
  const after = await balance()
  report.check('150 - 100 + 25 leaves 75', /^\$75(\.00)?$/.test(after), after)
  await closeWindow(bot)
}

async function tooLittleMoneyIsRefused(): Promise<void> {
  serverCommand(`eco set ${username} 50`)
  serverCommand(`minecraft:clear ${username}`)
  await sleep(800)
  const confirm = await confirmMenu()
  if (!confirm) return
  const mark = bot.chatLog.length
  await clickNamed(bot, /^Yes$/)
  await sleep(1000)
  const chat = chatSince(bot, mark)
  report.check('a player who cannot afford it is refused', /cannot afford/.test(chat), chat)
  report.check('and keeps their money and gets nothing', (await balance()).startsWith('$50') && !inventoryCounts(bot).diamond, counts(bot))
  await closeWindow(bot)
  serverCommand(`eco set ${username} 150`)
  await sleep(500)
}

async function previewBuyButton(): Promise<void> {
  const preview = await runCommandForWindow(bot, `/previewkit ${shopKit}`)
  const buy = slotNamed(preview, /Buy Now/)
  report.check('the preview has a Buy Now button', buy >= 0, itemLore(preview.slots[buy]).join(' | '))
  if (buy < 0) return
  const confirm = await clickNamed(bot, /Buy Now/)
  report.check('Buy Now opens the confirm menu', /Buy for/.test(title(confirm)), title(confirm))
  await closeWindow(bot)
}

async function kitCommandForABuyOnlyPlayer(): Promise<void> {
  const opened = nextWindow(bot, 2000)
  bot.chat(`/kit ${shopKit}`)
  const confirm = await opened
  report.check('/kit <priced kit> opens the confirm menu for a buy-only player', /Buy for/.test(title(confirm)), title(confirm))
  await closeWindow(bot)
}

async function kitBlockSellsTheKit(): Promise<void> {
  await sleep(500)
  const holograms = Object.values(bot.entities)
    .filter(entity => entity.name === 'armor_stand' && entity.position.distanceTo(blockAt.offset(0.5, 1, 0.5)) < 3)
    .map(entity => ((entity.metadata ?? []) as unknown[]).filter(value => typeof value !== 'number' && typeof value !== 'boolean')
      .map(plainText).find(text => text.length > 2) ?? '')
  report.check('the CLAIM block hologram shows the price', holograms.some(text => /buy for \$100/.test(text)), holograms.join(' | '))
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  const opened = nextWindow(bot, 2000)
  const digging = bot.dig(bot.blockAt(blockAt)!, 'ignore').catch(() => undefined)
  await sleep(150)
  bot.stopDigging()
  await digging
  const confirm = await opened
  report.check('left-click on the block opens the confirm menu', /Buy for/.test(title(confirm)), title(confirm))
  await closeWindow(bot)
}

async function linkKitSendsTheLink(): Promise<void> {
  const reply = await say(bot, `/kit ${linkKit}`)
  report.check('a link kit sends its link to a buy-only player', /example\.com\/store/.test(reply), reply)
}

async function cleanUp(): Promise<void> {
  serverCommand(`op ${username}`)
  await sleep(500)
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  await sleep(300)
  await say(bot, '/kitadmin remove', 500)
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} air`)
  for (const kit of [shopKit, linkKit]) {
    await runCommandForWindow(bot, `/kitadmin edit ${kit}`)
    await clickNamed(bot, /General Options/)
    await clickNamed(bot, /Destroy Kit/)
    await sleep(400)
    log('cleanup:', await say(bot, kit))
  }
  serverCommand(`minecraft:clear ${username}`)
  serverCommand(`deop ${username}`)
  serverCommand('forceload remove 395 395 405 405')
  serverCommand('difficulty easy')
}

async function run(): Promise<void> {
  await sleep(1500)
  await setUpAsAdmin()
  await noCancelsThePurchase()
  await yesBuysTheKit()
  await tooLittleMoneyIsRefused()
  await previewBuyButton()
  await kitCommandForABuyOnlyPlayer()
  await kitBlockSellsTheKit()
  await linkKitSendsTheLink()
}

runScenario(bot, report, run, cleanUp)
