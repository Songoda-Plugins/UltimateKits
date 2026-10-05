import fs from 'node:fs'
import path from 'node:path'
import {
  sleep, log, serverCommand, plainText, itemName, itemLore, topSlots, connect, chatSince, nextWindow,
  closeWindow, runCommandForWindow, inventoryCounts, describeCounts, createReport,
  type Window, type ChatLoggingBot,
} from './lib/bot.ts'

const CONFIG = path.resolve(import.meta.dirname, '../run/plugins/UltimateKits/config.yml')
const username = 'E2E' + Math.random().toString(36).slice(2, 10)
const singleUseKit = 'e2esingle' + Math.random().toString(36).slice(2, 5)
const bot = connect(username)
const report = createReport()

const title = (window: Window | null | undefined) => plainText(window?.title)
const counts = (who: ChatLoggingBot = bot) => describeCounts(inventoryCounts(who))

async function say(text: string, waitMs = 1000): Promise<string> {
  const mark = bot.chatLog.length
  bot.chat(text)
  await sleep(waitMs)
  return chatSince(bot, mark)
}

function slotNamed(window: Window, name: RegExp): number {
  return topSlots(window).findIndex(item => !!item && name.test(itemName(item)))
}

async function previewBackButtonReturnsToTheSelector(): Promise<void> {
  const selector = await runCommandForWindow(bot, '/kit')
  const opened = nextWindow(bot)
  await bot.clickWindow(slotNamed(selector, /^Tools$/), 0, 0)
  const preview = await opened
  const back = preview ? slotNamed(preview, /Back/) : -1
  report.check('a preview opened from /kit has a Back button', back >= 0, preview ? title(preview) : '(no preview)')
  if (back < 0) return
  const returned = nextWindow(bot)
  await bot.clickWindow(back, 0, 0)
  report.check('Back returns to the kit selector', /Server kits/.test(title(await returned)))
  await closeWindow(bot)
}

async function aFullInventoryRefusesTheClaim(): Promise<void> {
  serverCommand(`clear ${username}`)
  for (let i = 0; i < 36; i++) serverCommand(`item replace entity ${username} container.${i} with cobblestone 64`)
  await sleep(1000)
  const answer = await say('/kit tools')
  report.check('a full inventory refuses the claim', /too full/.test(answer), answer)
  report.check('and gives nothing', !inventoryCounts(bot).stone_pickaxe, counts())
  const retry = await say('/kit tools')
  report.check('a refused claim does not start the cooldown', /too full/.test(retry), retry)
  serverCommand(`clear ${username}`)
  await sleep(500)
}

async function aSingleUseKitIsOnlyGivenOnce(): Promise<void> {
  serverCommand(`give ${username} emerald 1`)
  await sleep(500)
  await say(`/kitadmin createkit ${singleUseKit}`)
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${singleUseKit}`)
  const emerald = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'emerald')
  await bot.clickWindow(emerald, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(300)
  let opened = nextWindow(bot)
  await bot.clickWindow(slotNamed(editor, /General Options/), 0, 0)
  const general = await opened
  await bot.clickWindow(slotNamed(general!, /Change Delay/), 0, 0)
  await sleep(500)
  opened = nextWindow(bot, 2500)
  bot.chat('-1')
  await opened
  await closeWindow(bot)
  serverCommand(`clear ${username}`)
  await sleep(600)

  const first = await say(`/kit ${singleUseKit}`)
  report.check('a single-use kit is given the first time', /received kit/.test(first) && inventoryCounts(bot).emerald === 1, `${first} / ${counts()}`)
  const second = await say(`/kit ${singleUseKit}`)
  report.check('and refused the second time', /only receive kit/.test(second), second)
  const selector = await runCommandForWindow(bot, '/kit')
  const lore = itemLore(selector.slots[slotNamed(selector, new RegExp(singleUseKit, 'i'))]).join(' | ')
  report.check('the selector says it was already claimed', /already claimed/.test(lore), lore)
  await closeWindow(bot)
}

async function theCancelWordAbandonsAPrompt(): Promise<void> {
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${singleUseKit}`)
  await bot.clickWindow(slotNamed(editor, /Add Command/), 0, 0)
  await sleep(500)
  const reopened = nextWindow(bot, 2500)
  const answer = await say('cancel', 1500)
  log('after cancel:', answer || '(no message)', '/ menu:', title(await reopened) || '(none)')
  const check = await runCommandForWindow(bot, `/kitadmin edit ${singleUseKit}`)
  report.check('cancel adds nothing to the kit', !topSlots(check).some(item => /Command reward/.test(itemName(item))))
  await closeWindow(bot)
}

async function destroySingleUseKit(): Promise<void> {
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${singleUseKit}`)
  const opened = nextWindow(bot)
  await bot.clickWindow(slotNamed(editor, /General Options/), 0, 0)
  const general = await opened
  await bot.clickWindow(slotNamed(general!, /Destroy Kit/), 0, 0)
  await sleep(500)
  log('destroy:', await say(singleUseKit))
  serverCommand(`clear ${username}`)
}

async function tabCompletion(): Promise<void> {
  const kits = await bot.tabComplete('/kit ').catch(() => [])
  const names = kits.map(entry => typeof entry === 'string' ? entry : (entry as { match: string }).match)
  report.check('/kit tab-completes the kits', names.includes('tools') && names.includes('better_tools'), names.join(','))
  const admin = await bot.tabComplete('/kitadmin ').catch(() => [])
  log('/kitadmin completions:', admin.map(entry => typeof entry === 'string' ? entry : (entry as { match: string }).match).join(','))
}

async function selectorReorderMode(): Promise<void> {
  let selector = await runCommandForWindow(bot, '/kit')
  const before = topSlots(selector).map(item => itemName(item)).filter(name => /Tools/.test(name))
  const tools = slotNamed(selector, /^Tools$/)
  const hint = itemLore(selector.slots[tools]).join(' | ')
  report.check('an admin sees the reorder hint', /Middle-Click/.test(hint), hint)
  let reopened = nextWindow(bot, 1500)
  await bot.clickWindow(tools, 2, 3)
  selector = (await reopened) ?? bot.currentWindow!
  const editLore = itemLore(selector.slots[slotNamed(selector, /^Tools$/)]).join(' | ')
  report.check('middle-click enters edit mode', /Edit Mode/.test(editLore), editLore)
  reopened = nextWindow(bot, 1500)
  await bot.clickWindow(slotNamed(selector, /^Tools$/), 1, 0)
  selector = (await reopened) ?? bot.currentWindow!
  const after = topSlots(selector).map(item => itemName(item)).filter(name => /Tools/.test(name))
  report.check('right-click in edit mode moves the kit right', after[0] === before[1] && after[1] === before[0], `${before} -> ${after}`)
  reopened = nextWindow(bot, 1500)
  await bot.clickWindow(slotNamed(selector, /^Tools$/), 0, 0)
  await reopened
  await closeWindow(bot)
}

async function rouletteSpinsToTheEnd(): Promise<void> {
  const kit = 'e2espin' + Math.random().toString(36).slice(2, 5)
  serverCommand(`give ${username} gold_ingot 2`)
  await sleep(500)
  await say(`/kitadmin createkit ${kit}`)
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${kit}`)
  const gold = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'gold_ingot')
  await bot.clickWindow(gold, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(300)
  const reopened = nextWindow(bot, 1500)
  await bot.clickWindow(slotNamed(editor, /Kit Animation/), 0, 0)
  await reopened
  await closeWindow(bot)
  serverCommand(`clear ${username}`)
  await sleep(600)

  const started = Date.now()
  const mark = bot.chatLog.length
  await runCommandForWindow(bot, `/kit ${kit}`)
  while (bot.currentWindow && Date.now() - started < 30000) await sleep(250)
  await sleep(500)
  const answer = chatSince(bot, mark)
  log(`the spin took ${(Date.now() - started) / 1000}s`)
  report.check('the roulette pays out when the spin ends', inventoryCounts(bot).gold_ingot === 2 && /You got/.test(answer), `${answer} / ${counts()}`)
  report.check('and closes itself', !bot.currentWindow)

  const editorAgain = await runCommandForWindow(bot, `/kitadmin edit ${kit}`)
  const opened = nextWindow(bot)
  await bot.clickWindow(slotNamed(editorAgain, /General Options/), 0, 0)
  const general = await opened
  await bot.clickWindow(slotNamed(general!, /Destroy Kit/), 0, 0)
  await sleep(500)
  await say(kit)
  serverCommand(`clear ${username}`)
}

async function starterKitOnFirstJoin(): Promise<void> {
  const original = fs.readFileSync(CONFIG, 'utf8')
  try {
    fs.writeFileSync(CONFIG, original.replace(/Starter Kit: ".*"/, 'Starter Kit: "tools"'))
    serverCommand('kitadmin reload')
    await sleep(1500)
    const newcomer = connect('E2E' + Math.random().toString(36).slice(2, 10))
    await new Promise<void>(resolve => newcomer.once('spawn', () => resolve()))
    await sleep(2500)
    report.check('a first join receives the starter kit', inventoryCounts(newcomer).stone_pickaxe === 1, counts(newcomer))
    log('newcomer chat:', newcomer.chatLog.join(' | '))
    newcomer.quit()
    await sleep(500)
  } finally {
    fs.writeFileSync(CONFIG, original)
    serverCommand('kitadmin reload')
    await sleep(1000)
  }
}

async function run(): Promise<void> {
  await sleep(1500)
  serverCommand(`op ${username}`)
  serverCommand(`clear ${username}`)
  await sleep(600)
  await previewBackButtonReturnsToTheSelector()
  await aFullInventoryRefusesTheClaim()
  await aSingleUseKitIsOnlyGivenOnce()
  await theCancelWordAbandonsAPrompt()
  await destroySingleUseKit()
  await tabCompletion()
  await selectorReorderMode()
  await rouletteSpinsToTheEnd()
  await starterKitOnFirstJoin()
}

bot.once('spawn', async () => {
  log(`spawned as ${username}`)
  try {
    await run()
  } catch (error) {
    report.error(error)
  } finally {
    serverCommand(`clear ${username}`)
    serverCommand(`deop ${username}`)
  }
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
