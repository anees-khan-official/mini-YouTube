import { useState } from 'react'
import { EMOJI, STICKERS } from '../utils/emoji.js'

const TABS = [['emoji', 'Emoji'], ['stickers', 'Stickers']]
const choice = 'grid place-items-center rounded-lg transition hover:bg-surface2 disabled:opacity-50'
// a press must not take the cursor out of the text box
const keepFocus = (event) => event.preventDefault()

/** Emoji go into the text; a sticker is sent at once. */
export default function EmojiPanel({ onEmoji, onSticker, busy }) {
  const [tab, setTab] = useState('emoji')

  return (
    <div role="group" aria-label="Emoji and stickers" className="mt-2 rounded-xl border border-line bg-bg p-2">
      <div className="mb-2 flex gap-2">
        {TABS.map(([id, label]) => (
          <button key={id} type="button" onClick={() => setTab(id)} aria-pressed={tab === id} className={`chip h-8! ${tab === id ? 'chip-on' : ''}`}>{label}</button>
        ))}
      </div>
      {/* keyed, so that each tab starts at its top */}
      <div key={tab} className="max-h-44 overflow-y-auto overscroll-contain">
        {tab === 'emoji' ? (
          <div className="grid grid-cols-[repeat(auto-fill,minmax(2.25rem,1fr))]">
            {EMOJI.map((emoji) => (
              <button key={emoji} type="button" onMouseDown={keepFocus} onClick={() => onEmoji(emoji)} className={`${choice} h-9 text-xl`}>{emoji}</button>
            ))}
          </div>
        ) : (
          <div className="grid grid-cols-[repeat(auto-fill,minmax(4.5rem,1fr))] gap-1">
            {STICKERS.map(({ id, name }) => (
              <button key={id} type="button" disabled={busy} onClick={() => onSticker(id)} aria-label={`Send ${name} sticker`} className={`${choice} p-1`}>
                <img src={`/stickers/${id}.svg`} alt="" className="size-16" />
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}
