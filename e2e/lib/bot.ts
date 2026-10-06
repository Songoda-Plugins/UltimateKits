import fs from 'node:fs'
import path from 'node:path'
import mineflayer, { type Bot } from 'mineflayer'
import prismarineItem from 'prismarine-item'

export type Window = NonNullable<Bot['currentWindow']>
export type Item = NonNullable<Window['slots'][number]>
export type Position = Bot['entity']['position']
export type Counts = Record<string, number>
export type ChatLoggingBot = Bot & { chatLog: string[] }

type ItemComponent = { type: string, data: unknown }

const BOT_VERSION = '26.1'
// Its typings declare an ES default export, but at runtime module.exports is the loader itself.
const itemLoader = prismarineItem as unknown as typeof prismarineItem.default
const ItemClass = itemLoader(BOT_VERSION)
const CONSOLE_FIFO = path.resolve(import.meta.dirname, '../../run/console.in')

export const sleep = (ms: number) => new Promise<void>(resolve => setTimeout(resolve, ms))
export const log = (...args: unknown[]) => console.log(new Date().toISOString().slice(11, 23), ...args)

export function serverCommand(command: string): void {
  fs.writeFileSync(CONSOLE_FIFO, command + '\n', { flag: 'a' })
}

function unwrapNbt(value: unknown): unknown {
  if (value && typeof value === 'object' && 'type' in value && 'value' in value) return unwrapNbt(value.value)
  if (Array.isArray(value)) return value.map(unwrapNbt)
  if (value && typeof value === 'object') {
    return Object.fromEntries(Object.entries(value).map(([key, inner]) => [key, unwrapNbt(inner)]))
  }
  return value
}

export function plainText(component: unknown): string {
  component = unwrapNbt(component)
  if (component == null) return ''
  if (typeof component === 'string') {
    try { return plainText(JSON.parse(component)) } catch { return component }
  }
  if (Array.isArray(component)) return component.map(plainText).join('')
  if (typeof component !== 'object') return String(component)
  const { text, '': unnamed, extra } = component as { text?: string, ''?: string, extra?: unknown }
  const extraText = extra ? ([] as unknown[]).concat(extra).map(plainText).join('') : ''
  return (text ?? unnamed ?? '') + extraText
}

function itemComponent(item: Item | null | undefined, type: string): unknown {
  const components = (item as { components?: ItemComponent[] } | null | undefined)?.components
  return components?.find(component => component.type === type)?.data
}

export const itemName = (item: Item | null | undefined): string =>
  plainText(itemComponent(item, 'custom_name') ?? itemComponent(item, 'item_name')) || (item?.displayName ?? '')
export const itemLore = (item: Item | null | undefined): string[] =>
  ((itemComponent(item, 'lore') ?? []) as unknown[]).map(plainText)
export const describeItem = (item: Item | null | undefined): string =>
  item ? `${item.name}x${item.count} "${itemName(item)}"` : 'empty'

export const topSlots = (window: Window): (Item | null)[] => window.slots.slice(0, window.inventoryStart)

export function connect(username: string): ChatLoggingBot {
  const bot = mineflayer.createBot({ host: 'localhost', port: 25565, username, version: BOT_VERSION, auth: 'offline' })
  const chatLog: string[] = []
  bot.on('messagestr', message => { chatLog.push(message); log('CHAT', message) })
  bot.on('kicked', reason => log('KICKED', JSON.stringify(reason)))
  bot.on('error', error => log('ERROR', error.message))
  return Object.assign(bot, { chatLog })
}

export const chatSince = (bot: ChatLoggingBot, mark: number): string => bot.chatLog.slice(mark).join('\n')

export function nextWindow(bot: Bot, timeoutMs = 4000): Promise<Window | null> {
  return new Promise(resolve => {
    const onOpen = (window: Window) => { clearTimeout(timer); resolve(window) }
    const timer = setTimeout(() => { bot.removeListener('windowOpen', onOpen); resolve(null) }, timeoutMs)
    bot.once('windowOpen', onOpen)
  })
}

export async function closeWindow(bot: Bot): Promise<void> {
  if (!bot.currentWindow) return
  bot.closeWindow(bot.currentWindow)
  await sleep(300)
}

export async function runCommandForWindow(bot: Bot, command: string): Promise<Window> {
  await closeWindow(bot)
  const opened = nextWindow(bot)
  bot.chat(command)
  const window = await opened
  if (!window) throw new Error(`${command} opened no window`)
  return window
}

export function rawClick(bot: Bot, window: Window, slot: number, mouseButton: number, mode: number): void {
  bot._client.write('window_click', {
    windowId: window.id,
    stateId: (window as { stateId?: number }).stateId ?? -1,
    slot,
    mouseButton,
    mode,
    changedSlots: [],
    cursorItem: ItemClass.toNotch(window.selectedItem),
  })
}

export function inventoryCounts(bot: Bot): Counts {
  const counts: Counts = {}
  for (const item of bot.inventory.items()) counts[item.name] = (counts[item.name] ?? 0) + item.count
  return counts
}

export const describeCounts = (counts: Counts): string =>
  Object.entries(counts).sort().map(([name, n]) => `${name}=${n}`).join(',') || '(empty)'
export const sameCounts = (a: Counts, b: Counts): boolean => describeCounts(a) === describeCounts(b)

export function createReport() {
  const results: boolean[] = []
  return {
    check(name: string, ok: boolean, detail = ''): void {
      results.push(ok)
      log(ok ? 'PASS' : 'FAIL', name, detail)
    },
    error(error: unknown): void {
      results.push(false)
      log('ERROR', error instanceof Error ? error.stack : error)
    },
    failures: (): number => results.filter(ok => !ok).length,
    summary: (): string => `${results.filter(Boolean).length}/${results.length} passed`,
  }
}

export type Hand = 'main' | 'off'
let sequence = 1000

// Mineflayer always clicks with the main hand. A vanilla client that gets no result from the main
// hand repeats the click with the off hand, so a scenario has to send that second packet itself.
export function useOnBlock(bot: Bot, position: Position, hand: Hand): void {
  bot._client.write('block_place', {
    location: position, direction: 1, hand: hand === 'main' ? 0 : 1,
    cursorX: 0.5, cursorY: 1, cursorZ: 0.5, insideBlock: false, sequence: sequence++, worldBorderHit: false,
  })
}

export function useItem(bot: Bot, hand: Hand): void {
  bot._client.write('use_item', {
    hand: hand === 'main' ? 0 : 1, sequence: sequence++,
    rotation: { x: 0, y: 0 },
  })
}
