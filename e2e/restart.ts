// One scenario across a server restart, so it is not a *.test.ts and run.sh skips it by default:
//   E2E_PHASE=setup e2e/run.sh restart.ts && E2E_PHASE=verify e2e/run.sh restart.ts
import {
  sleep, log, serverCommand, plainText, itemName, itemLore, topSlots, connect, chatSince, nextWindow,
  closeWindow, runCommandForWindow, inventoryCounts, describeCounts, createReport,
} from './lib/bot.ts'
import { Vec3 } from 'vec3'

const phase = process.env.E2E_PHASE ?? 'setup'
const username = 'E2EPersist'
const rouletteKit = 'e2eroulette'
const blockAt = new Vec3(300, 100, 300)
const bot = connect(username)
const report = createReport()

async function say(text: string, waitMs = 1000): Promise<string> {
  const mark = bot.chatLog.length
  bot.chat(text)
  await sleep(waitMs)
  return chatSince(bot, mark)
}

function decorNearTheBlock(): { displayItems: number, holograms: string[] } {
  const near = Object.values(bot.entities)
    .filter(entity => entity !== bot.entity && entity.position.distanceTo(blockAt.offset(0.5, 1, 0.5)) < 3)
  return {
    displayItems: near.filter(entity => entity.name === 'item').length,
    holograms: near.filter(entity => entity.name === 'armor_stand')
      .map(entity => Array.from((entity.metadata ?? []) as unknown[], plainText).find(text => text.length > 2) ?? ''),
  }
}

async function goToTheBlock(): Promise<void> {
  serverCommand(`forceload add 295 295 305 305`)
  serverCommand(`fill 295 99 295 305 99 305 stone`)
  await sleep(800)
  serverCommand(`tp ${username} 298.5 100 300.5 -90 0`)
  serverCommand(`gamemode survival ${username}`)
  await sleep(2500)
}

async function setup(): Promise<void> {
  serverCommand(`op ${username}`)
  serverCommand(`clear ${username}`)
  await goToTheBlock()
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} chest`)
  await sleep(600)
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true)
  await sleep(400)
  const bound = await say('/kitadmin set better_tools')
  report.check('the block is bound', /set to/.test(bound), bound)
  await sleep(2500)
  const decor = decorNearTheBlock()
  report.check('one display item and the hologram before the restart', decor.displayItems === 1 && decor.holograms.length === 2,
    JSON.stringify(decor))

  const claimed = await say('/kit better_tools')
  report.check('better_tools is claimed (or still cooling down from an earlier run)', /received kit|wait/.test(claimed), claimed)

  serverCommand(`clear ${username}`)
  serverCommand(`give ${username} diamond 1`)
  await sleep(600)
  await say(`/kitadmin createkit ${rouletteKit}`)
  const editor = await runCommandForWindow(bot, `/kitadmin edit ${rouletteKit}`)
  const diamond = editor.slots.findIndex((item, i) => i >= editor.inventoryStart && item?.name === 'diamond')
  await bot.clickWindow(diamond, 0, 0)
  await sleep(200)
  await bot.clickWindow(10, 0, 0)
  await sleep(300)
  const animation = topSlots(editor).findIndex(item => /Kit Animation/.test(itemName(item)))
  const reopened = nextWindow(bot, 1500)
  await bot.clickWindow(animation, 0, 0)
  await reopened
  await sleep(300)
  await closeWindow(bot)
  await sleep(600)
  serverCommand(`clear ${username}`)
  await sleep(500)

  const roulette = await runCommandForWindow(bot, `/kit ${rouletteKit}`)
  report.check('claiming a ROULETTE kit opens the roulette', plainText(roulette.title).toLowerCase().includes(rouletteKit), plainText(roulette.title))
  const again = nextWindow(bot, 1500)
  bot.closeWindow(roulette)
  report.check('the roulette cannot be closed early', !!(await again))
  report.check('nothing is paid before the spin ends', !inventoryCounts(bot).diamond, describeCounts(inventoryCounts(bot)))
  log('quitting mid-spin')
}

async function verify(): Promise<void> {
  await sleep(2500)
  report.check('the reward of the interrupted roulette is paid on rejoin', inventoryCounts(bot).diamond === 1,
    describeCounts(inventoryCounts(bot)))
  const refused = await say('/kit better_tools')
  report.check('the better_tools cooldown survived the restart', /wait/.test(refused), refused)

  await goToTheBlock()
  const decor = decorNearTheBlock()
  report.check('exactly one display item and one hologram after the restart', decor.displayItems === 1 && decor.holograms.length === 2,
    JSON.stringify(decor))
  const preview = nextWindow(bot, 2000)
  await bot.activateBlock(bot.blockAt(blockAt)!)
  report.check('the kit block still works after the restart', /Previewing kit/.test(plainText((await preview)?.title)))
  await closeWindow(bot)

  const editor = await runCommandForWindow(bot, `/kitadmin edit ${rouletteKit}`)
  report.check('the kit made in the editor survived the restart', editor.slots[10]?.name === 'diamond')
  const animation = topSlots(editor).find(item => /Kit Animation/.test(itemName(item)))
  report.check('and kept its ROULETTE animation', /ROULETTE/i.test(itemLore(animation).join(' ')), itemLore(animation).join(' | '))
  await closeWindow(bot)
}

async function cleanUp(): Promise<void> {
  await bot.lookAt(blockAt.offset(0.5, 0.5, 0.5), true).catch(() => undefined)
  await sleep(400)
  await say('/kitadmin remove', 500)
  serverCommand(`setblock ${blockAt.x} ${blockAt.y} ${blockAt.z} air`)
  await runCommandForWindow(bot, `/kitadmin edit ${rouletteKit}`)
  const general = topSlots(bot.currentWindow!).findIndex(item => /General Options/.test(itemName(item)))
  const opened = nextWindow(bot, 1500)
  await bot.clickWindow(general, 0, 0)
  const options = await opened
  const destroy = topSlots(options!).findIndex(item => /Destroy Kit/.test(itemName(item)))
  await bot.clickWindow(destroy, 0, 0)
  await sleep(500)
  log('cleanup:', await say(rouletteKit, 1000))
  serverCommand(`clear ${username}`)
  serverCommand(`deop ${username}`)
  serverCommand('forceload remove 295 295 305 305')
}

bot.once('spawn', async () => {
  log(`spawned as ${username} for phase ${phase}`)
  try {
    if (phase === 'setup') await setup()
    else {
      await verify()
      await cleanUp()
    }
  } catch (error) {
    report.error(error)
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
