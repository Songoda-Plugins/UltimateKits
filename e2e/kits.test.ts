import {
  sleep, log, serverCommand, plainText, itemName, itemLore, describeItem, topSlots, connect, chatSince, nextWindow,
  closeWindow, runCommandForWindow, rawClick, inventoryCounts, describeCounts, sameCounts, createReport,
  type Window, type Position,
} from './lib/bot.ts'

type ClickKind = 'shift' | 'numberKey' | 'drag'
type SlotPicker = (window: Window) => number

const username = 'E2E' + Math.random().toString(36).slice(2, 10)
const bot = connect(username)
const report = createReport()
let chestPosition: Position | undefined

const openKits = () => runCommandForWindow(bot, '/kit')
const toolsSlot: SlotPicker = window => topSlots(window).findIndex(item => item && /tools/i.test(itemName(item)))
const emptyPairSlot: SlotPicker = window =>
  topSlots(window).findIndex((item, i, slots) => !item && i + 1 < slots.length && !slots[i + 1])

async function openFreshChest(): Promise<Window> {
  await closeWindow(bot)
  const { x, y, z } = chestPosition!
  serverCommand(`setblock ${x} ${y} ${z} air`)
  serverCommand(`setblock ${x} ${y} ${z} chest{Items:[{Slot:0b,id:"minecraft:diamond",count:5},{Slot:1b,id:"minecraft:emerald",count:5}]}`)
  await sleep(600)
  const chest = bot.blockAt(chestPosition!)
  if (!chest) throw new Error(`no block loaded at ${chestPosition}`)
  return bot.openContainer(chest)
}

async function resetInventoryToDirt(): Promise<void> {
  serverCommand(`clear ${username}`)
  serverCommand(`give ${username} dirt 64`)
  await sleep(600)
}

const disallowedClicks: Record<ClickKind, (window: Window, slot: number) => void | Promise<void>> = {
  shift: (window, slot) => rawClick(bot, window, slot, 0, 1),
  numberKey: (window, slot) => rawClick(bot, window, slot, 0, 2),
  async drag(window, slot) {
    const dirt = window.slots.findIndex((item, i) => i >= window.inventoryStart && item?.name === 'dirt')
    await bot.clickWindow(dirt, 0, 0)
    await sleep(200)
    rawClick(bot, window, -999, 0, 5)
    rawClick(bot, window, slot, 1, 5)
    rawClick(bot, window, slot + 1, 1, 5)
    rawClick(bot, window, -999, 2, 5)
  },
}

async function attemptClick(kind: ClickKind, open: () => Promise<Window>, pickSlot: SlotPicker) {
  await resetInventoryToDirt()
  const window = await open()
  const slot = pickSlot(window)
  const before = inventoryCounts(bot)
  const slotBefore = describeItem(window.slots[slot])
  await disallowedClicks[kind](window, slot)
  await sleep(800)
  const slotAfter = describeItem(window.slots[slot])
  await closeWindow(bot)
  await sleep(500)
  const after = inventoryCounts(bot)
  return { moved: !sameCounts(before, after), counts: `${describeCounts(before)} -> ${describeCounts(after)}`, slotBefore, slotAfter }
}

async function kitMenuShowsTheDefaultKits(): Promise<void> {
  const window = await openKits()
  report.check('kit menu title comes from lang.yml', plainText(window.title) === 'Server kits', plainText(window.title))
  const slot = toolsSlot(window)
  report.check('the default tools kit is listed', slot >= 0, `slot ${slot}`)
  log('tools lore:', itemLore(window.slots[slot]).join(' | '))
  await closeWindow(bot)
}

async function disallowedClicksMoveNothing(): Promise<void> {
  for (const kind of Object.keys(disallowedClicks) as ClickKind[]) {
    const control = await attemptClick(kind, openFreshChest, kind === 'drag' ? emptyPairSlot : () => 0)
    report.check(`control: ${kind} moves items in a vanilla chest`, control.moved, control.counts)
    const menu = await attemptClick(kind, openKits, kind === 'drag' ? emptyPairSlot : toolsSlot)
    report.check(`${kind} in the kit menu moves nothing`, !menu.moved, menu.counts)
    report.check(`${kind} leaves the kit menu slot as it was`, menu.slotBefore === menu.slotAfter, `${menu.slotBefore} -> ${menu.slotAfter}`)
  }
  serverCommand(`clear ${username}`)
  await sleep(500)
}

async function leftClickPreviewsWithoutGiving(): Promise<void> {
  const window = await openKits()
  const opened = nextWindow(bot)
  await bot.clickWindow(toolsSlot(window), 0, 0)
  const preview = await opened
  report.check('left-click opens the preview', /tools/i.test(plainText(preview?.title)), plainText(preview?.title))
  report.check('the preview shows the kit items', !!preview && topSlots(preview).some(item => item?.name === 'stone_pickaxe'))
  report.check('the preview gives nothing', !inventoryCounts(bot).stone_pickaxe, describeCounts(inventoryCounts(bot)))
  await closeWindow(bot)
}

async function rightClickClaim(): Promise<string> {
  const window = await openKits()
  const mark = bot.chatLog.length
  await bot.clickWindow(toolsSlot(window), 1, 0)
  await sleep(1500)
  await closeWindow(bot)
  return chatSince(bot, mark)
}

async function claimWithoutPermissionIsRefused(): Promise<void> {
  const chat = await rightClickClaim()
  report.check('a claim without the kit permission is refused', /do not have permission to use kit Tools/.test(chat), chat)
  report.check('the refused claim gives nothing', !inventoryCounts(bot).stone_pickaxe, describeCounts(inventoryCounts(bot)))
}

async function rightClickClaimsThenCooldownRefuses(): Promise<void> {
  serverCommand(`op ${username}`)
  await sleep(500)
  const chat = await rightClickClaim()
  report.check('right-click claims the kit', inventoryCounts(bot).stone_pickaxe === 1,
    `${describeCounts(inventoryCounts(bot))} / ${chat}`)

  const mark = bot.chatLog.length
  bot.chat('/kit tools')
  await sleep(1000)
  const refusal = chatSince(bot, mark)
  report.check('an immediate second claim is refused by the cooldown', /You need to wait/.test(refusal), refusal)
  report.check('the cooldown refusal gives nothing more', inventoryCounts(bot).stone_pickaxe === 1,
    describeCounts(inventoryCounts(bot)))
}

async function run(): Promise<void> {
  await sleep(1500)
  serverCommand('forceload add 145 145 155 155')
  serverCommand('fill 145 99 145 155 99 155 stone')
  serverCommand('fill 145 100 145 155 104 155 air')
  await sleep(1000)
  serverCommand(`tp ${username} 150.5 100 150.5 -90 0`)
  await sleep(2500)
  chestPosition = bot.entity.position.floored().offset(2, 0, 0)
  await kitMenuShowsTheDefaultKits()
  await disallowedClicksMoveNothing()
  await leftClickPreviewsWithoutGiving()
  await claimWithoutPermissionIsRefused()
  await rightClickClaimsThenCooldownRefuses()
}

bot.once('spawn', async () => {
  log(`spawned as ${username}, protocol ${bot.protocolVersion}`)
  try {
    await run()
  } catch (error) {
    report.error(error)
  } finally {
    if (chestPosition) serverCommand(`setblock ${chestPosition.x} ${chestPosition.y} ${chestPosition.z} air`)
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
