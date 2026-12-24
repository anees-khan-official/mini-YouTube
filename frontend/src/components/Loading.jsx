import { LoaderCircle } from 'lucide-react'

export default function Loading() {
  return (
    <div role="status" className="flex justify-center py-16 text-muted">
      <LoaderCircle className="size-7 animate-spin" aria-label="Loading" />
    </div>
  )
}
