import fs from 'node:fs'
import path from 'node:path'
import {
  sleep, log, randomName, serverCommand, itemName, itemLore, describeItem, topSlots, title, slotNamed, describeMenu,
  connect, chatSince, say, closeWindow, runCommandForWindow, clickNamed, answerPrompt, inventoryCounts, counts,
  createReport, runScenario, type Window,
} from './lib/bot.ts'

const username = randomName()
const kitName = randomName('e2e', 5)
const cloneName = kitName + 'c'
const categoryName = randomName('Cat', 4)
const bot = connect(username)
const report = createReport()

async function openEditor(): Promise<Window> {
  return runCommandForWindow(bot, `/kitadmin edit ${kitName}`)
}

async function createAndFillAKit(): Promise<void> {
  const created = await say(bot, `/kitadmin createkit ${kitName}`)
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
  log('inventory after the first close:', counts(bot))

  editor = await openEditor()
  report.check('reopening shows the saved items', editor.slots[10]?.name === 'dirt' && editor.slots[11]?.name === 'diamond',
    `${describeItem(editor.slots[10])} ${describeItem(editor.slots[11])}`)
  await closeWindow(bot)
  await sleep(700)
  log('inventory after opening and closing again:', counts(bot))
  report.check('opening and closing the editor does not hand the admin another copy of the kit',
    (inventoryCounts(bot).dirt ?? 0) <= 16 && (inventoryCounts(bot).diamond ?? 0) <= 3, counts(bot))
}

async function addACommandThroughTheChatPrompt(): Promise<void> {
  serverCommand(`clear ${username}`)
  await sleep(500)
  await openEditor()
  const { prompt, reply, reopened } = await answerPrompt(bot, /Add Command/, 'say hello {player}')
  report.check('Add Command asks for the command in chat', /Enter a command/.test(prompt), prompt)
  report.check('answering the prompt confirms it', /has been added/.test(reply), reply)
  report.check('answering the prompt reopens the editor', /editing kit/.test(title(reopened)), title(reopened))
  if (reopened) {
    const command = topSlots(reopened).find(item => /Command reward|say hello/.test(itemName(item) + itemLore(item).join(' ')))
    report.check('the command reward shows in the item area', !!command, describeMenu(reopened))
  }
  log('inventory after a prompt round:', counts(bot))
  report.check('a prompt round does not hand the admin copies of the rewards', !inventoryCounts(bot).dirt, counts(bot))
  await closeWindow(bot)
  await sleep(500)
}

async function functionModeChangesTheChance(): Promise<void> {
  const editor = await openEditor()
  await clickNamed(bot, /Switch To Item Editing/)
  await sleep(500)
  const before = itemLore(bot.currentWindow?.slots[10]).join(' | ')
  await bot.clickWindow(10, 1, 1)
  await sleep(600)
  const after = itemLore(bot.currentWindow?.slots[10]).join(' | ')
  log('function lore before:', before)
  log('function lore after shift-right:', after)
  report.check('shift-right-click in function mode lowers the chance', /Chance: 100%/.test(before) && /Chance: 95%/.test(after), after)
  report.check('function mode does not hand out the reward', !inventoryCounts(bot).dirt, counts(bot))
  await closeWindow(bot)
  await sleep(700)
  report.check('closing in function mode hands out nothing', !inventoryCounts(bot).dirt, counts(bot))
  void editor
}

async function generalOptionsChangeTheDelay(): Promise<void> {
  await openEditor()
  const general = await clickNamed(bot, /General Options/)
  report.check('General Options opens', /General Options/.test(title(general)), title(general))
  const { prompt, reply, reopened } = await answerPrompt(bot, /Change Delay/, '30')
  report.check('the delay prompt asks for seconds', /delay in seconds/.test(prompt), prompt)
  const delayLore = reopened ? itemLore(reopened.slots[slotNamed(reopened, /Change Delay/)]).join(' | ') : ''
  report.check('the delay answer returns to General Options showing the new value', /General Options/.test(title(reopened)) && /^Currently set to: 30s \|/.test(delayLore),
    `${title(reopened)} / ${delayLore} / ${reply}`)

  const bad = await answerPrompt(bot, /Change Delay/, 'soon')
  report.check('a non-number delay is refused', /is not a number/.test(bad.reply), bad.reply)
  log('after a refused delay the menu is:', title(bad.reopened) || '(none)')
  await closeWindow(bot)
}

async function guiOptionsHideTheKit(): Promise<void> {
  await openEditor()
  const gui = await clickNamed(bot, /GUI Options/)
  report.check('GUI Options opens', /GUI Options/.test(title(gui)), title(gui))
  const reopened = await clickNamed(bot, /Hide kit/)
  const hiddenLore = itemLore((reopened ?? bot.currentWindow)?.slots[slotNamed((reopened ?? bot.currentWindow)!, /Hide kit/)]).join(' | ')
  report.check('the hidden toggle shows Hidden', /Hidden/.test(hiddenLore), hiddenLore)
  const selector = await runCommandForWindow(bot, '/kit')
  const listed = topSlots(selector).some(item => new RegExp(kitName, 'i').test(itemName(item)))
  report.check('a hidden kit is not listed in /kit', !listed, describeMenu(selector))
  await closeWindow(bot)
}

async function sellingOptionsWithoutAnEconomy(): Promise<void> {
  await openEditor()
  const selling = await clickNamed(bot, /Selling Options/)
  report.check('Selling Options opens', /Selling Options/.test(title(selling)), title(selling))
  log('selling options:', describeMenu(selling!))
  const mark = bot.chatLog.length
  await clickNamed(bot, /Set kit price/)
  await sleep(800)
  const priceAnswer = chatSince(bot, mark)
  report.check('setting a price without an economy explains why not', /economy plugin/.test(priceAnswer), priceAnswer)
  if (!bot.currentWindow) await runCommandForWindow(bot, `/kitadmin edit ${kitName}`).then(() => clickNamed(bot, /Selling Options/))
  const link = await answerPrompt(bot, /Set kit link/, 'https://example.com/store')
  report.check('a link can be set', /Selling Options/.test(title(link.reopened)), `${title(link.reopened)} / ${link.reply}`)
  await closeWindow(bot)

  const kitFile = fs.readFileSync(path.resolve(import.meta.dirname, `../run/plugins/UltimateKits/kits/${kitName}.yml`), 'utf8')
  report.check('the link is stored in the kit file', /example\.com\/store/.test(kitFile), kitFile.split('\n').filter(line => /Link|Price/.test(line)).join(' / '))
}

async function cloneTheKit(): Promise<void> {
  await openEditor()
  const { prompt, reply } = await answerPrompt(bot, /Clone Kit/, cloneName)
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
  const { prompt, reply, reopened } = await answerPrompt(bot, /Create Category/, categoryName)
  report.check('Create Category asks for a name', /category name/.test(prompt), prompt)
  report.check('the new category is listed', !!reopened && slotNamed(reopened, new RegExp(categoryName)) >= 0,
    `${reply} / ${reopened ? describeMenu(reopened) : '(no menu)'}`)
  await closeWindow(bot)

  await openEditor()
  await clickNamed(bot, /General Options/)
  const assigned = await answerPrompt(bot, /Set Category/, categoryName)
  report.check('a kit can be put into the category', /added to category/.test(assigned.reply), assigned.reply)
  await closeWindow(bot)

  await openEditor()
  await clickNamed(bot, /GUI Options/)
  await clickNamed(bot, /Hide kit/)
  await closeWindow(bot)
  const selector = await runCommandForWindow(bot, '/kit')
  log('/kit with a category:', title(selector), '|', describeMenu(selector))
  const category = slotNamed(selector, new RegExp(categoryName))
  report.check('/kit shows the category', category >= 0, describeMenu(selector))
  if (category >= 0) {
    const inside = await clickNamed(bot, new RegExp(categoryName))
    report.check('the category lists its kit', !!inside && slotNamed(inside, new RegExp(kitName, 'i')) >= 0,
      inside ? `${title(inside)}: ${describeMenu(inside)}` : '(no menu)')
  }
  await closeWindow(bot)

  await runCommandForWindow(bot, '/kitadmin categories')
  const mark = bot.chatLog.length
  await clickNamed(bot, new RegExp(categoryName), 1)
  await sleep(800)
  const removed = chatSince(bot, mark)
  report.check('right-click removes a category', /removed/.test(removed), removed)
  await closeWindow(bot)
}

async function destroy(name: string): Promise<void> {
  await runCommandForWindow(bot, `/kitadmin edit ${name}`)
  await clickNamed(bot, /General Options/)
  const mark = bot.chatLog.length
  await clickNamed(bot, /Destroy Kit/)
  await sleep(600)
  const prompt = chatSince(bot, mark)
  const answer = await say(bot, name, 1200)
  report.check(`destroying ${name} asks for the name and confirms`, /to destroy this kit/.test(prompt) && /destroyed successfully/.test(answer),
    `${prompt} / ${answer}`)
  await closeWindow(bot)
  const gone = await say(bot, `/kitadmin edit ${name}`)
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

runScenario(bot, report, run, async () => {
  serverCommand(`clear ${username}`)
  serverCommand(`deop ${username}`)
})
