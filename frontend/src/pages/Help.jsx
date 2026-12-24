import { ChevronDown, CircleQuestionMark, Sparkles } from 'lucide-react'
import { Link } from 'react-router-dom'
import { openAssistant } from '../utils/assistant.js'

const questions = [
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
  ['Can I install MiniTube on my phone?', 'Yes: choose Install app in the menu and follow the steps for your phone.'],
  ['How do I report a video?', 'Press Report under the video, choose a reason and send it. An admin looks at it.'],
]

export default function Help() {
  return (
    <div className="mx-auto max-w-160">
      <h1 className="mb-4 flex items-center gap-2.5"><CircleQuestionMark className="size-6 text-glow" />Help</h1>
      <button className="btn btn-primary mb-4 w-full" onClick={openAssistant}><Sparkles className="size-4.5" />Ask the AI Assistant</button>
      <div className="flex flex-col gap-2.5">
        {questions.map(([question, answer]) => (
          <details key={question} className="card group px-4 py-3.5">
            <summary className="flex cursor-pointer list-none items-center justify-between gap-3 text-sm font-semibold">
              {question}<ChevronDown className="size-4 shrink-0 transition group-open:rotate-180" />
            </summary>
            <p className="mt-2 text-sm text-muted">{answer}</p>
          </details>
        ))}
      </div>
      <p className="mt-5 text-sm text-muted">Something else? <Link to="/feedback" className="font-semibold text-glow">Send us feedback</Link>.</p>
    </div>
  )
}
