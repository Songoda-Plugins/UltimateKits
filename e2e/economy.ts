// Needs Vault, an economy and a permission plugin, so it is not a *.test.ts:
//   E2E_ECONOMY=1 e2e/run.sh economy.ts
import {
  sleep, log, serverCommand, plainText, itemName, itemLore, topSlots, connect, chatSince, nextWindow,
  closeWindow, runCommandForWindow, inventoryCounts, describeCounts, createReport,
  type Window,
} from './lib/bot.ts'
import { Vec3 } from 'vec3'

const username = 'E2E' + Math.random().toString(36).slice(2, 10)
const shopKit = 'e2eshop' + Math.random().toString(36).slice(2, 5)
const linkKit = shopKit + 'l'
const blockAt = new Vec3(400, 100, 400)
const bot = connect(username)
const report = createReport()

const title = (window: Window | null | undefined) => plainText(window?.title)
const counts = () => describeCounts(inventoryCounts(bot))

async function say(text: string, waitMs = 1000): Promise<string> {
  const mark = bot.chatLog.length
  bot.chat(text)
  await sleep(waitMs)
  return chatSince(bot, mark)
}

function slotNamed(window: Window, name: RegExp): number {
  return topSlots(window).findIndex(item => !!item && name.test(itemName(item)))
}

async function click(name: RegExp, button = 0): Promise<Window | null> {
  const window = bot.currentWindow
  if (!window) throw new Error(`no window open to click ${name}`)
  const slot = slotNamed(window, name)
  if (slot < 0) throw new Error(`no ${name} in ${title(window)}`)
  const opened = nextWindow(bot, 1500)
  await bot.clickWindow(slot, button, 0)
  return opened
}

async function answer(button: RegExp, text: string): Promise<string> {
  await click(button)
  await sleep(500)
  const reopened = nextWindow(bot, 2500)
  const reply = await say(text, 300)
  await reopened
  return reply
}

async function balance(): Promise<string> {
  const reply = await say('/balance', 700)
  return reply.match(/\$[\d,.]+/)?.[0] ?? reply
}

async function setUpAsAdmin(): Promise<void> {
  serverCommand('difficulty peaceful')
  serverCommand(`op ${username}`)
  serverCommand(`clear ${username}`)
  serverCommand(`give ${username} diamond 1`)
  await sleep(800)
  await say(`/kitadmin createkit ${shopKit}`)
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${shopKit}`)
  const diamond = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'diamond')
  await bot.clickWindow(diamond, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(300)
  const money = await answer(/Add Economy/, '25')
  report.check('Add Economy adds a money reward', /has been added/.test(money), money)
  await click(/Selling Options/)
  const price = await answer(/Set kit price/, '100')
  log('price answer:', price || '(no message)')
  const priceLore = itemLore(bot.currentWindow?.slots[slotNamed(bot.currentWindow!, /Set kit price/)]).join(' | ')
  report.check('a price can be set once an economy is installed', /100/.test(priceLore), priceLore)
  await closeWindow(bot)

  await say(`/kitadmin createkit ${linkKit}`)
  await runCommandForWindow(bot, `/kitadmin edit ${linkKit}`)
  await click(/Selling Options/)
  await answer(/Set kit link/, 'https://example.com/store')
  await closeWindow(bot)

  serverCommand('forceload add 395 395 405 405')
  serverCommand('fill 395 99 395 405 99 405 stone')
  await sleep(800)
  serverCommand(`tp ${username} 398.5 100 400.5 -90 0`)
  serverCommand(`gamemode survival ${username}`)
  await sleep(2500)
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} chest`)
  await sleep(600)
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  await sleep(400)
  await say(`/kitadmin set ${shopKit}`)
  for (let i = 0; i < 2; i++) {
    bot.setControlState('sneak', true)
    await sleep(300)
    const opened = nextWindow(bot, 2000)
    await bot.activateBlock(bot.blockAt(blockAt)!)
    await opened
    bot.setControlState('sneak', false)
    await click(/Switch kit type/)
    await closeWindow(bot)
  }

  serverCommand(`deop ${username}`)
  serverCommand(`clear ${username}`)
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
  await click(/^No$/)
  await sleep(800)
  report.check('No cancels the purchase', /Purchase cancelled/.test(chatSince(bot, mark)), chatSince(bot, mark))
  report.check('No takes no money and gives nothing', (await balance()) === before && !inventoryCounts(bot).diamond, `${before} -> ${await balance()} / ${counts()}`)
  await closeWindow(bot)
}

async function yesBuysTheKit(): Promise<void> {
  const confirm = await confirmMenu()
  if (!confirm) return
  const mark = bot.chatLog.length
  await click(/^Yes$/)
  await sleep(1200)
  const chat = chatSince(bot, mark)
  report.check('Yes buys the kit', /purchased kit/.test(chat) && inventoryCounts(bot).diamond === 1, `${chat} / ${counts()}`)
  report.check('the money reward is announced', /received \$25/.test(chat), chat)
  const after = await balance()
  report.check('150 - 100 + 25 leaves 75', /^\$75(\.00)?$/.test(after), after)
  await closeWindow(bot)
}

async function tooLittleMoneyIsRefused(): Promise<void> {
  serverCommand(`eco set ${username} 50`)
  serverCommand(`clear ${username}`)
  await sleep(800)
  const confirm = await confirmMenu()
  if (!confirm) return
  const mark = bot.chatLog.length
  await click(/^Yes$/)
  await sleep(1000)
  const chat = chatSince(bot, mark)
  report.check('a player who cannot afford it is refused', /cannot afford/.test(chat), chat)
  report.check('and keeps their money and gets nothing', (await balance()).startsWith('$50') && !inventoryCounts(bot).diamond, counts())
  await closeWindow(bot)
  serverCommand(`eco set ${username} 150`)
  await sleep(500)
}

async function previewBuyButton(): Promise<void> {
  const preview = await runCommandForWindow(bot, `/previewkit ${shopKit}`)
  const buy = slotNamed(preview, /Buy Now/)
  report.check('the preview has a Buy Now button', buy >= 0, itemLore(preview.slots[buy]).join(' | '))
  if (buy < 0) return
  const confirm = await click(/Buy Now/)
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
    .map(entity => Array.from((entity.metadata ?? []) as unknown[], plainText).find(text => text.length > 2) ?? '')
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
  const reply = await say(`/kit ${linkKit}`)
  report.check('a link kit sends its link to a buy-only player', /example\.com\/store/.test(reply), reply)
}

async function cleanUp(): Promise<void> {
  serverCommand(`op ${username}`)
  await sleep(500)
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  await sleep(300)
  await say('/kitadmin remove', 500)
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} air`)
  for (const kit of [shopKit, linkKit]) {
    await runCommandForWindow(bot, `/kitadmin edit ${kit}`)
    await click(/General Options/)
    await click(/Destroy Kit/)
    await sleep(400)
    log('cleanup:', await say(kit))
  }
  serverCommand(`clear ${username}`)
  serverCommand(`deop ${username}`)
  serverCommand('forceload remove 395 395 405 405')
  serverCommand('difficulty easy')
}

bot.once('spawn', async () => {
  log(`spawned as ${username}`)
  try {
    await sleep(1500)
    await setUpAsAdmin()
    await noCancelsThePurchase()
    await yesBuysTheKit()
    await tooLittleMoneyIsRefused()
    await previewBuyButton()
    await kitCommandForABuyOnlyPlayer()
    await kitBlockSellsTheKit()
    await linkKitSendsTheLink()
  } catch (error) {
    report.error(error)
  }
  await cleanUp().catch(error => report.error(error))
  log(report.summary())
  bot.quit()
  setTimeout(() => process.exit(report.failures() ? 1 : 0), 300)
})
bot.once('end', reason => {
  if (!bot.entity) {
    log('ERROR never spawned:', reason)
    process.exit(1)
  }
})
