// no flags: Windows has no pictures for them
export const EMOJI = ('😀 😃 😄 😁 😆 😅 🤣 😂 🙂 😉 😊 😇 🥰 😍 🤩 😘 😋 😜 🤪 😎 🤓 🥳 😏 😌 😴 🤔 🤨 😐 🙄 😬 😢 😭 😤 😠 🤯 😳 🥺 😱 🤗 🤭 '
  + '👍 👎 👏 🙌 🤝 🙏 🤲 💪 👌 ✌️ 🤟 👋 ❤️ 🧡 💛 💚 💙 💜 🖤 💔 💯 🔥 ⭐ ✨ 🎉 🎂 🎁 🎬 🎵 🏆 ⚽ 🏏 🌹 🌙 ☀️ 🕌').split(' ')

// MiniTube's own stickers, in public/stickers. A sticker is a comment holding only its code.
export const STICKERS = [
  { id: 'wah', name: 'Wah' },
  { id: 'haha', name: 'Haha' },
  { id: 'love', name: 'Love' },
  { id: 'fire', name: 'Fire' },
  { id: 'wow', name: 'Wow' },
  { id: 'sad', name: 'Sad' },
  { id: 'top', name: 'Top' },
  { id: 'shukriya', name: 'Shukriya' },
]

export const stickerCode = (id) => `[sticker:${id}]`
export const stickerOf = (text) => STICKERS.find((sticker) => text === stickerCode(sticker.id))
