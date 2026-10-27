import {
  sleep, log, randomName, serverCommand, plainText, itemName, itemLore, describeItem, title, slotNamed, connect,
  chatSince, say, nextWindow, closeWindow, inventoryCounts, describeCounts, counts, createReport, runScenario,
  useOnBlock, topSlots, type Window, type Position,
} from './lib/bot.ts'

const username = randomName()
const bot = connect(username)
const report = createReport()
let kitBlock: Position

async function lookAtKitBlock(): Promise<void> {
  await bot.lookAt(kitBlock.offset(0.5, 0.5, 0.5), true)
  await sleep(200)
}

async function rightClickKitBlock(): Promise<Window | null> {
  await closeWindow(bot)
  await lookAtKitBlock()
  const opened = nextWindow(bot, 2500)
  await bot.activateBlock(bot.blockAt(kitBlock)!)
  return opened
}

async function leftClickKitBlock(): Promise<{ window: Window | null, chat: string }> {
  await closeWindow(bot)
  await lookAtKitBlock()
  const mark = bot.chatLog.length
  const opened = nextWindow(bot, 2000)
  const digging = bot.dig(bot.blockAt(kitBlock)!, 'ignore').catch(() => undefined)
  await sleep(150)
  bot.stopDigging()
  await digging
  const window = await opened
  return { window, chat: chatSince(bot, mark) }
}

// Entity metadata index of the no-gravity flag; kit block display items set it, a dropped item does not.
const NO_GRAVITY = 5

function entitiesNearKitBlock(): string[] {
  return Object.values(bot.entities)
    .filter(entity => entity !== bot.entity && entity.position.distanceTo(kitBlock.offset(0.5, 1, 0.5)) < 3)
    .map(entity => {
      const meta = (entity.metadata ?? []) as unknown[]
      const texts = meta.filter(value => typeof value !== 'boolean').map(plainText)
        .filter(text => text && text.length > 1 && !/^\d+$/.test(text))
      const floating = entity.name === 'item' && meta[NO_GRAVITY] === true ? ' floating' : ''
      return `${entity.name}${entity.displayName ? '(' + entity.displayName + ')' : ''}${floating} ${texts.join(' / ')}`
    })
}

async function giveTo(command: string): Promise<void> {
  serverCommand(command)
  await sleep(700)
}

async function bindTheToolsKit(): Promise<void> {
  const { x, y, z } = kitBlock
  serverCommand(`setblock ${x} ${y} ${z} chest`)
  await sleep(600)
  await lookAtKitBlock()
  const answer = await say(bot, '/kitadmin set tools', 800)
  report.check('/kitadmin set binds the block', /Kit Tools set to/.test(answer), answer)
  await sleep(2500)
  const nearby = entitiesNearKitBlock()
  log('entities near the kit block:', nearby.join(' | ') || '(none)')
  report.check('a hologram appears over the new kit block', nearby.some(text => /Tools/.test(text)), nearby.join(' | '))
}

async function rightClickPreviews(): Promise<void> {
  const window = await rightClickKitBlock()
  report.check('right-click on a kit block opens the preview', /Previewing kit/.test(plainText(window?.title)), plainText(window?.title))
  report.check('the right-click did not open the chest itself', plainText(window?.title) !== 'Chest')
  await closeWindow(bot)
}

async function leftClickClaims(): Promise<void> {
  const { chat: answer } = await leftClickKitBlock()
  report.check('left-click on a CLAIM block claims the kit', /received kit Tools/.test(answer) && inventoryCounts(bot).stone_pickaxe === 1,
    `${answer} / ${counts(bot)}`)
  const second = await leftClickKitBlock()
  report.check('a second left-click is refused by the cooldown', /wait/.test(second.chat), second.chat)
}

async function sneakRightClickOpensBlockEditor(): Promise<Window | null> {
  bot.setControlState('sneak', true)
  await sleep(300)
  const window = await rightClickKitBlock()
  bot.setControlState('sneak', false)
  await sleep(300)
  report.check('sneak + right-click as admin opens the block editor', /This block contains/.test(plainText(window?.title)), plainText(window?.title))
  return window
}

async function switchBlockType(expectedHologram: RegExp, label: string): Promise<void> {
  const window = await sneakRightClickOpensBlockEditor()
  if (!window) return
  const typeSlot = slotNamed(window, /Switch kit type/)
  const reopened = nextWindow(bot, 2000)
  await bot.clickWindow(typeSlot, 0, 0)
  report.check(`switching to ${label} keeps the block editor open`, /This block contains/.test(plainText((await reopened)?.title)))
  await closeWindow(bot)
  await sleep(1500)
  const nearby = entitiesNearKitBlock()
  report.check(`the hologram follows the switch to ${label}`, nearby.some(text => expectedHologram.test(text)), nearby.join(' | '))
}

async function decorMenuNamesThePotion(): Promise<void> {
  const editor = await sneakRightClickOpensBlockEditor()
  if (!editor) return
  const opened = nextWindow(bot, 2000)
  await bot.clickWindow(slotNamed(editor, /Decor Options/), 0, 0)
  const decor = await opened
  const potion = decor ? topSlots(decor).find(item => item?.name === 'potion') : undefined
  // The client shows a potion's own name over item_name; only custom_name outranks it.
  report.check('the decor menu names its potion with a custom name', /Toggle Particles/.test(plainText(potion?.customName)),
    `${describeItem(potion)} customName=${plainText(potion?.customName)}`)
  await closeWindow(bot)
}

async function leftClickOnPreviewBlockPreviews(): Promise<void> {
  const nearby = entitiesNearKitBlock()
  report.check('a fresh binding is a PREVIEW block with a matching hologram', nearby.some(text => /Click to Preview!/.test(text)), nearby.join(' | '))
  const { window } = await leftClickKitBlock()
  report.check('left-click on a PREVIEW block previews', /Previewing kit/.test(plainText(window?.title)), plainText(window?.title))
  await closeWindow(bot)
}

async function keyRedeemsOnCrateBlock(): Promise<void> {
  serverCommand(`clear ${username}`)
  await sleep(300)
  const noKey = await leftClickKitBlock()
  report.check('a crate block without a key asks for one', /need the right key/.test(noKey.chat), noKey.chat)

  await giveTo(`kitadmin key tools Regular ${username} 2`)
  const key = bot.inventory.items().find(item => item.name === 'tripwire_hook')
  report.check('/kitadmin key gives two key items', key?.count === 2, describeItem(key))
  log('key lore:', itemName(key), '|', itemLore(key).join(' | '))
  await bot.equip(key!, 'hand')
  await sleep(300)
  const redeemed = await leftClickKitBlock()
  const counts = inventoryCounts(bot)
  const rewardCount = Object.entries(counts).filter(([name]) => name.startsWith('stone_')).reduce((sum, [, n]) => sum + n, 0)
  report.check('left-click with a key redeems it', /redeemed a key/.test(redeemed.chat), redeemed.chat)
  report.check('a Regular key gives 3 of the 5 rewards', rewardCount === 3, describeCounts(counts))
  report.check('exactly one key was used', counts.tripwire_hook === 1, describeCounts(counts))
}

async function crateOpensFromTheHand(): Promise<void> {
  serverCommand(`clear ${username}`)
  await giveTo(`kitadmin crate ${username} tools Ultra 1`)
  const crate = bot.inventory.items().find(item => /Crate/.test(itemName(item)))
  report.check('/kitadmin crate gives a crate item', !!crate, describeItem(crate))
  if (!crate) return
  log('crate:', describeItem(crate), '|', itemLore(crate).join(' | '))
  await bot.equip(crate, 'hand')
  await bot.lookAt(bot.entity.position.offset(0, 5, 0), true)
  const mark = bot.chatLog.length
  bot.activateItem()
  await sleep(1200)
  bot.deactivateItem()
  const answer = chatSince(bot, mark)
  const counts = inventoryCounts(bot)
  report.check('right-clicking the air with an Ultra crate gives all 5 rewards', /opened a crate/.test(answer) && counts.stone_pickaxe === 1 && counts.stone_axe === 1,
    `${answer} / ${describeCounts(counts)}`)
  report.check('the crate was consumed', !bot.inventory.items().some(item => /Crate/.test(itemName(item))), describeCounts(counts))
}

// What a vanilla client sends for a right click with an empty main hand: the main hand first, and
// the off hand only when the main hand had nothing to do with the block - true for stone, not for
// a chest, which the client counts as used.
async function offHandCrateOn(block: 'chest' | 'stone'): Promise<void> {
  const target = kitBlock.offset(0, 0, 2)
  serverCommand(`setblock ${target.x} ${target.y} ${target.z} ${block}`)
  await sleep(600)
  await bot.lookAt(target.offset(0.5, 0.5, 0.5), true)
  await sleep(300)
  await say(bot, '/kitadmin set tools', 600)
  serverCommand(`clear ${username}`)
  serverCommand(`kitadmin crate ${username} tools Ultra 1`)
  await sleep(800)
  const crate = bot.inventory.items().find(item => /Crate/.test(itemName(item)))!
  await bot.equip(crate, 'off-hand')
  await sleep(400)
  const mark = bot.chatLog.length
  const opened = nextWindow(bot, 1500)
  useOnBlock(bot, target, 'main')
  if (block === 'stone') useOnBlock(bot, target, 'off')
  const window = await opened
  await sleep(800)
  const answer = chatSince(bot, mark)
  const above = bot.blockAt(target.offset(0, 1, 0))?.name
  log(`off-hand crate on a ${block} kit block:`, title(window) || '(no menu)', '/', JSON.stringify(answer), '/ above:', above, '/', counts(bot))
  report.check(`off-hand crate on a ${block} kit block: the click does one thing, not two`,
    !(window && /opened a crate/.test(answer)), `${title(window) || '(no menu)'} / ${answer}`)
  report.check(`off-hand crate on a ${block} kit block places no chest`, above === 'air', String(above))
  await closeWindow(bot)
  await bot.lookAt(target.offset(0.5, 0.5, 0.5), true)
  await sleep(300)
  await say(bot, '/kitadmin remove', 500)
  serverCommand(`setblock ${target.x} ${target.y} ${target.z} air`)
  serverCommand(`setblock ${target.x} ${target.y + 1} ${target.z} air`)
  serverCommand(`clear ${username}`)
  await sleep(500)
}

async function mine(): Promise<string> {
  await lookAtKitBlock()
  const mark = bot.chatLog.length
  await bot.dig(bot.blockAt(kitBlock)!, 'ignore').catch(error => log('dig ended:', error.message))
  await sleep(800)
  return chatSince(bot, mark)
}

async function nonAdminCannotMineKitBlockAway(): Promise<void> {
  serverCommand(`deop ${username}`)
  serverCommand(`clear ${username}`)
  await sleep(600)
  const answer = await mine()
  const block = bot.blockAt(kitBlock)
  report.check('a non-admin cannot mine a kit block away', block?.name === 'chest', `${block?.name} / ${answer}`)
}

async function adminBreaksOnlyWhileSneaking(): Promise<void> {
  serverCommand(`op ${username}`)
  await sleep(600)
  const standing = await mine()
  report.check('an admin who is not sneaking is told how to break it', bot.blockAt(kitBlock)?.name === 'chest' && /Sneak while breaking/.test(standing), standing)
  bot.setControlState('sneak', true)
  await sleep(300)
  const sneaking = await mine()
  bot.setControlState('sneak', false)
  report.check('an admin breaks it while sneaking, which unbinds it', bot.blockAt(kitBlock)?.name === 'air' && /unassigned/.test(sneaking), sneaking)
  await sleep(1500)
  const leftovers = entitiesNearKitBlock().filter(text => !/^item\(Item\) *$/.test(text))
  report.check('no hologram or display item is left behind', leftovers.length === 0, leftovers.join(' | '))
}

async function run(): Promise<void> {
  await sleep(1500)
  serverCommand(`forceload add 195 195 205 205`)
  // Folia runs console commands on different regions, so the chunks must be loaded before the fill.
  await sleep(1500)
  serverCommand(`fill 195 99 195 205 99 205 stone`)
  serverCommand(`fill 195 100 195 205 104 205 air`)
  await sleep(1000)
  serverCommand(`tp ${username} 200.5 100 200.5 -90 0`)
  serverCommand(`gamemode survival ${username}`)
  await sleep(2500)
  kitBlock = bot.entity.position.floored().offset(2, 0, 0)
  serverCommand(`op ${username}`)
  await sleep(500)
  // Run by the bot, not the console: on Folia only the area's own region may look up its entities.
  await say(bot, '/kill @e[type=item,x=195,y=99,z=195,dx=10,dy=6,dz=10]')
  await bindTheToolsKit()
  await rightClickPreviews()
  await leftClickOnPreviewBlockPreviews()
  await decorMenuNamesThePotion()
  await switchBlockType(/Left-Click with a key/, 'CRATE')
  await keyRedeemsOnCrateBlock()
  await switchBlockType(/Left-Click to Claim/, 'CLAIM')
  serverCommand(`clear ${username}`)
  await sleep(300)
  await leftClickClaims()
  await crateOpensFromTheHand()
  await offHandCrateOn('chest')
  await offHandCrateOn('stone')
  await nonAdminCannotMineKitBlockAway()
  await adminBreaksOnlyWhileSneaking()
}

runScenario(bot, report, run, async () => {
  if (kitBlock) {
    serverCommand(`op ${username}`)
    await sleep(300)
    await lookAtKitBlock().catch(() => undefined)
    bot.chat('/kitadmin remove')
    await sleep(500)
    serverCommand(`setblock ${kitBlock.x} ${kitBlock.y} ${kitBlock.z} air`)
  }
  serverCommand(`clear ${username}`)
  serverCommand(`deop ${username}`)
})
