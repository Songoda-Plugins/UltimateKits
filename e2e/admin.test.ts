import fs from 'node:fs'
import path from 'node:path'
import {
  sleep, log, serverCommand, plainText, itemName, itemLore, describeItem, topSlots, connect, chatSince, nextWindow,
  closeWindow, runCommandForWindow, inventoryCounts, describeCounts, createReport,
  type Window,
} from './lib/bot.ts'

const username = 'E2E' + Math.random().toString(36).slice(2, 10)
const kitName = 'e2e' + Math.random().toString(36).slice(2, 7)
const cloneName = kitName + 'c'
const categoryName = 'Cat' + Math.random().toString(36).slice(2, 6)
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

function describeMenu(window: Window): string {
  return topSlots(window).map((item, i) => item && !/Glass Pane/.test(itemName(item)) ? `${i}:${itemName(item)}` : '')
    .filter(Boolean).join(', ')
}

async function clickNamed(name: RegExp, button = 0, mode = 0): Promise<Window | null> {
  const window = bot.currentWindow
  if (!window) throw new Error(`no window open to click ${name}`)
  const slot = slotNamed(window, name)
  if (slot < 0) throw new Error(`no ${name} in ${title(window)}: ${describeMenu(window)}`)
  const opened = nextWindow(bot, 1500)
  await bot.clickWindow(slot, button, mode)
  return opened
}

async function answerPrompt(button: RegExp, answer: string): Promise<{ prompt: string, reply: string, reopened: Window | null }> {
  const mark = bot.chatLog.length
  await clickNamed(button)
  await sleep(600)
  const prompt = chatSince(bot, mark)
  const replyMark = bot.chatLog.length
  const reopened = nextWindow(bot, 2500)
  bot.chat(answer)
  const window = await reopened
  await sleep(300)
  return { prompt, reply: chatSince(bot, replyMark), reopened: window }
}

async function openEditor(): Promise<Window> {
  return runCommandForWindow(bot, `/kitadmin edit ${kitName}`)
}

async function createAndFillAKit(): Promise<void> {
  const created = await say(`/kitadmin createkit ${kitName}`)
  report.check('createkit creates the kit', /Created kit/.test(created), created)

  let editor = await openEditor()
  report.check('the editor opens with its title', /editing kit/.test(title(editor)), title(editor))
  log('editor:', describeMenu(editor))
  const dirt = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'dirt')
  await bot.clickWindow(dirt, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(200)
  const diamonds = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'diamond')
  await bot.clickWindow(diamonds, 0, 0)
  await sleep(200)
  await bot.clickWindow(11, 0, 0)
  await sleep(400)
  report.check('items can be placed into the item area', editor.slots[10]?.name === 'dirt' && editor.slots[11]?.name === 'diamond',
    `${describeItem(editor.slots[10])} ${describeItem(editor.slots[11])}`)
  const bottom = editor.slots.slice(editor.inventoryStart).filter(item => item?.name === 'dirt' || item?.name === 'diamond')
  report.check('placing moved them out of the admin inventory', bottom.length === 0, bottom.map(describeItem).join(', '))

  const mark = bot.chatLog.length
  await closeWindow(bot)
  await sleep(700)
  const saved = chatSince(bot, mark)
  report.check('closing the editor saves the kit', /saved successfully/.test(saved), saved)
  log('inventory after the first close:', counts())

  editor = await openEditor()
  report.check('reopening shows the saved items', editor.slots[10]?.name === 'dirt' && editor.slots[11]?.name === 'diamond',
    `${describeItem(editor.slots[10])} ${describeItem(editor.slots[11])}`)
  await closeWindow(bot)
  await sleep(700)
  log('inventory after opening and closing again:', counts())
  report.check('opening and closing the editor does not hand the admin another copy of the kit',
    (inventoryCounts(bot).dirt ?? 0) <= 16 && (inventoryCounts(bot).diamond ?? 0) <= 3, counts())
}

async function addACommandThroughTheChatPrompt(): Promise<void> {
  serverCommand(`clear ${username}`)
  await sleep(500)
  await openEditor()
  const { prompt, reply, reopened } = await answerPrompt(/Add Command/, 'say hello {player}')
  report.check('Add Command asks for the command in chat', /Enter a command/.test(prompt), prompt)
  report.check('answering the prompt confirms it', /has been added/.test(reply), reply)
  report.check('answering the prompt reopens the editor', /editing kit/.test(title(reopened)), title(reopened))
  if (reopened) {
    const command = topSlots(reopened).find(item => /Command reward|say hello/.test(itemName(item) + itemLore(item).join(' ')))
    report.check('the command reward shows in the item area', !!command, describeMenu(reopened))
  }
  log('inventory after a prompt round:', counts())
  report.check('a prompt round does not hand the admin copies of the rewards', !inventoryCounts(bot).dirt, counts())
  await closeWindow(bot)
  await sleep(500)
}

async function functionModeChangesTheChance(): Promise<void> {
  const editor = await openEditor()
  await clickNamed(/Switch To Item Editing/)
  await sleep(500)
  const before = itemLore(bot.currentWindow?.slots[10]).join(' | ')
  await bot.clickWindow(10, 1, 1)
  await sleep(600)
  const after = itemLore(bot.currentWindow?.slots[10]).join(' | ')
  log('function lore before:', before)
  log('function lore after shift-right:', after)
  report.check('shift-right-click in function mode lowers the chance', /Chance: 100%/.test(before) && /Chance: 95%/.test(after), after)
  report.check('function mode does not hand out the reward', !inventoryCounts(bot).dirt, counts())
  await closeWindow(bot)
  await sleep(700)
  report.check('closing in function mode hands out nothing', !inventoryCounts(bot).dirt, counts())
  void editor
}

async function generalOptionsChangeTheDelay(): Promise<void> {
  await openEditor()
  const general = await clickNamed(/General Options/)
  report.check('General Options opens', /General Options/.test(title(general)), title(general))
  const { prompt, reply, reopened } = await answerPrompt(/Change Delay/, '30')
  report.check('the delay prompt asks for seconds', /delay in seconds/.test(prompt), prompt)
  const delayLore = reopened ? itemLore(reopened.slots[slotNamed(reopened, /Change Delay/)]).join(' | ') : ''
  report.check('the delay answer returns to General Options showing the new value', /General Options/.test(title(reopened)) && /^Currently set to: 30s \|/.test(delayLore),
    `${title(reopened)} / ${delayLore} / ${reply}`)

  const bad = await answerPrompt(/Change Delay/, 'soon')
  report.check('a non-number delay is refused', /is not a number/.test(bad.reply), bad.reply)
  log('after a refused delay the menu is:', title(bad.reopened) || '(none)')
  await closeWindow(bot)
}

async function guiOptionsHideTheKit(): Promise<void> {
  await openEditor()
  const gui = await clickNamed(/GUI Options/)
  report.check('GUI Options opens', /GUI Options/.test(title(gui)), title(gui))
  const reopened = await clickNamed(/Hide kit/)
  const hiddenLore = itemLore((reopened ?? bot.currentWindow)?.slots[slotNamed((reopened ?? bot.currentWindow)!, /Hide kit/)]).join(' | ')
  report.check('the hidden toggle shows Hidden', /Hidden/.test(hiddenLore), hiddenLore)
  const selector = await runCommandForWindow(bot, '/kit')
  const listed = topSlots(selector).some(item => new RegExp(kitName, 'i').test(itemName(item)))
  report.check('a hidden kit is not listed in /kit', !listed, describeMenu(selector))
  await closeWindow(bot)
}

async function sellingOptionsWithoutAnEconomy(): Promise<void> {
  await openEditor()
  const selling = await clickNamed(/Selling Options/)
  report.check('Selling Options opens', /Selling Options/.test(title(selling)), title(selling))
  log('selling options:', describeMenu(selling!))
  const mark = bot.chatLog.length
  await clickNamed(/Set kit price/)
  await sleep(800)
  const priceAnswer = chatSince(bot, mark)
  report.check('setting a price without an economy explains why not', /economy plugin/.test(priceAnswer), priceAnswer)
  if (!bot.currentWindow) await runCommandForWindow(bot, `/kitadmin edit ${kitName}`).then(() => clickNamed(/Selling Options/))
  const link = await answerPrompt(/Set kit link/, 'https://example.com/store')
  report.check('a link can be set', /Selling Options/.test(title(link.reopened)), `${title(link.reopened)} / ${link.reply}`)
  await closeWindow(bot)

  const kitFile = fs.readFileSync(path.resolve(import.meta.dirname, `../run/plugins/UltimateKits/kits/${kitName}.yml`), 'utf8')
  report.check('the link is stored in the kit file', /example\.com\/store/.test(kitFile), kitFile.split('\n').filter(line => /Link|Price/.test(line)).join(' / '))
}

async function cloneTheKit(): Promise<void> {
  await openEditor()
  const { prompt, reply } = await answerPrompt(/Clone Kit/, cloneName)
  report.check('Clone Kit asks for a name', /name for the cloned kit/.test(prompt), prompt)
  report.check('cloning confirms the new kit', /Cloned kit/.test(reply), reply)
  await closeWindow(bot)
  const edit = await runCommandForWindow(bot, `/kitadmin edit ${cloneName}`).catch(() => null)
  report.check('the clone has the original rewards', edit?.slots[10]?.name === 'dirt', describeItem(edit?.slots[10]))
  await closeWindow(bot)
}

async function categories(): Promise<void> {
  const editor = await runCommandForWindow(bot, '/kitadmin categories')
  report.check('/kitadmin categories opens the category editor', /Category Editor/.test(title(editor)), title(editor))
  const { prompt, reply, reopened } = await answerPrompt(/Create Category/, categoryName)
  report.check('Create Category asks for a name', /category name/.test(prompt), prompt)
  report.check('the new category is listed', !!reopened && slotNamed(reopened, new RegExp(categoryName)) >= 0,
    `${reply} / ${reopened ? describeMenu(reopened) : '(no menu)'}`)
  await closeWindow(bot)

  await openEditor()
  await clickNamed(/General Options/)
  const assigned = await answerPrompt(/Set Category/, categoryName)
  report.check('a kit can be put into the category', /added to category/.test(assigned.reply), assigned.reply)
  await closeWindow(bot)

  await openEditor()
  await clickNamed(/GUI Options/)
  await clickNamed(/Hide kit/)
  await closeWindow(bot)
  const selector = await runCommandForWindow(bot, '/kit')
  log('/kit with a category:', title(selector), '|', describeMenu(selector))
  const category = slotNamed(selector, new RegExp(categoryName))
  report.check('/kit shows the category', category >= 0, describeMenu(selector))
  if (category >= 0) {
    const inside = await clickNamed(new RegExp(categoryName))
    report.check('the category lists its kit', !!inside && slotNamed(inside, new RegExp(kitName, 'i')) >= 0,
      inside ? `${title(inside)}: ${describeMenu(inside)}` : '(no menu)')
  }
  await closeWindow(bot)

  await runCommandForWindow(bot, '/kitadmin categories')
  const mark = bot.chatLog.length
  await clickNamed(new RegExp(categoryName), 1)
  await sleep(800)
  const removed = chatSince(bot, mark)
  report.check('right-click removes a category', /removed/.test(removed), removed)
  await closeWindow(bot)
}

async function destroy(name: string): Promise<void> {
  await runCommandForWindow(bot, `/kitadmin edit ${name}`)
  await clickNamed(/General Options/)
  const mark = bot.chatLog.length
  await clickNamed(/Destroy Kit/)
  await sleep(600)
  const prompt = chatSince(bot, mark)
  const answer = await say(name, 1200)
  report.check(`destroying ${name} asks for the name and confirms`, /to destroy this kit/.test(prompt) && /destroyed successfully/.test(answer),
    `${prompt} / ${answer}`)
  await closeWindow(bot)
  const gone = await say(`/kitadmin edit ${name}`)
  report.check(`${name} is gone afterwards`, /no kit/i.test(gone), gone)
}

async function run(): Promise<void> {
  await sleep(1500)
  serverCommand(`op ${username}`)
  serverCommand(`clear ${username}`)
  serverCommand(`give ${username} dirt 16`)
  serverCommand(`give ${username} diamond 3`)
  await sleep(800)
  await createAndFillAKit()
  await addACommandThroughTheChatPrompt()
  await functionModeChangesTheChance()
  await generalOptionsChangeTheDelay()
  await guiOptionsHideTheKit()
  await sellingOptionsWithoutAnEconomy()
  await cloneTheKit()
  await categories()
  await destroy(cloneName)
  await destroy(kitName)
}

bot.once('spawn', async () => {
  log(`spawned as ${username}, protocol ${bot.protocolVersion}`)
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
