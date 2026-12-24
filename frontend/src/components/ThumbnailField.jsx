import { ImagePlus } from 'lucide-react'
import { useState } from 'react'

const MAX_SIZE = 2 * 1024 * 1024 // the server checks this too

/** Chooses the cover picture of a video. current is the one it has now. */
export default function ThumbnailField({ file, current, onChange, disabled = false }) {
  const [preview, setPreview] = useState(null)
  const [problem, setProblem] = useState('')

  function choose(chosen) {
    if (!chosen) return
    if (!['image/jpeg', 'image/png'].includes(chosen.type)) setProblem('Choose a JPEG or PNG picture.')
    else if (chosen.size > MAX_SIZE) setProblem('The picture is larger than 2 MB.')
    else {
      setProblem('')
      const reader = new FileReader()
      reader.onload = () => setPreview({ file: chosen, url: reader.result })
      reader.readAsDataURL(chosen)
      onChange(chosen)
    }
  }

  const shown = file && preview?.file === file ? preview.url : current
  return (
    <div className="field">
      Thumbnail (optional)
      <label className={`relative grid aspect-video w-56 max-w-full cursor-pointer place-items-center overflow-clip rounded-xl border-2 border-dashed border-accent/50 bg-accent/5 text-center font-normal transition focus-within:border-accent hover:border-accent ${disabled ? 'pointer-events-none opacity-60' : ''}`}>
        {shown
          ? <img src={shown} alt="Thumbnail preview" className="absolute inset-0 size-full object-contain" />
          : <span className="flex flex-col items-center gap-1.5 px-3"><ImagePlus className="size-6 text-glow" />Choose a picture<br />JPEG or PNG, up to 2 MB</span>}
        <input type="file" className="sr-only" aria-label="Thumbnail picture" accept="image/jpeg,image/png" disabled={disabled} onChange={(event) => { choose(event.target.files[0]); event.target.value = '' }} />
      </label>
      {problem && <span role="alert" className="text-red-500">{problem}</span>}
    </div>
  )
}
