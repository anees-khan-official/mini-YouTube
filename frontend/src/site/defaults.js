// The texts of the website as they are built in. An admin can replace each part (Admin panel, Site
// content); a part that was never edited keeps these.

const faqs = [
  ['How do I upload a video?', 'Log in, press the camera button at the top (or + on a phone), choose a video file, add a title and a category, then press Upload.'],
  ['Which files can I upload?', 'Common video files such as MP4, MOV, WebM, MKV and AVI, up to 2 GB each.'],
  ['Where is my short video?', 'Videos under one minute appear under Shorts instead of Recommended and Trending.'],
  ['Why does a new video say "Processing"?', 'It is being converted so that it plays well on slow and fast connections. Longer videos take longer.'],
  ['What is the code in the picture at login?', 'It keeps automated programs out. Press the button next to it to get a new one.'],
  ['My upload stopped halfway.', 'Press Retry. The upload continues from the part that already arrived.'],
  ['How do I change or delete my video?', 'Open Your Videos in the menu; every video there has Edit and Delete.'],
  ['How do I change my channel name or photo?', 'Open Settings, then Channel.'],
  ['How do I change my password or delete my account?', 'Open Settings, then Account.'],
  ['I forgot my password.', 'Press "Forgot password?" on the Login page. A 6 digit code is sent to your email; use it to set a new password.'],
  ['How do I comment or reply?', 'Write under a video, or press the comment button on Shorts. Press Reply to answer someone. You can delete your own comments, and any comment on your videos.'],
  ['How do playlists work?', 'Press Playlist under a video (Save on Shorts) to add it to a list or make a new one. Your lists are under Playlists in the menu and only you can see them.'],
  ['How do I set my own thumbnail?', 'Choose a picture while uploading, or later in Your Videos, then Edit. JPEG or PNG, up to 2 MB.'],
  ['Why did a video start in the middle?', 'It continues where you left it. Press "Start over" to begin again. Signed in, this works on all your devices while watch history is on.'],
  ['How do I stop the next video from starting?', 'Turn off "Autoplay next" above the related videos, or in Settings, then Playback. You can also press Cancel while it counts down.'],
  ['Can I install Vistora on my phone?', 'Yes: choose Install app in the menu and follow the steps for your phone.'],
  ['How do I report a video?', 'Press Report under the video, choose a reason and send it. An admin looks at it.'],
]

const guide = [
  ['Getting started', ['Press Login at the top, then Register: name, email, password and the 5 digit code from the picture.', 'Browse the home page, use the search box, or pick a category chip to filter videos.', 'Open Install app in the menu to add Vistora to your phone.']],
  ['Watching videos', ['Press a video to play it. Choose quality and speed in the player.', 'Like it, save it to Watch Later or a playlist, or subscribe to the channel.', 'Keys: Space or K play/pause, arrows seek and volume, F full screen, M mute.']],
  ['Uploading', ['Press the camera button at the top (+ on a phone) and choose a video file, up to 2 GB.', 'Add a title, description and category, and optionally your own thumbnail.', 'Wait while it says "Processing". Videos under one minute appear under Shorts.']],
  ['Your library', ['History, Liked Videos, Watch Later, Playlists and Subscriptions are in the menu.', 'Your Videos lets you edit, delete or process a video again.', 'Your channel page shows analytics: totals, a 7 or 30 day graph and your most watched videos.']],
  ['Your account', ['Settings, then Channel: channel name, description and photo.', 'Settings, then Account: email, password, sign out other devices, delete account.', 'Settings, then Playback and Privacy: autoplay, speed, data saver and watch history.']],
]

export const DEFAULT_SITE = {
  siteName: 'Vistora',
  hero: { title1: 'Discover', title2: 'Amazing Videos', tagline: 'Watch • Learn • Enjoy', buttonText: 'Play Now' },
  faqs: faqs.map(([question, answer]) => ({ question, answer })),
  guide: guide.map(([title, steps]) => ({ title, steps })),
}
