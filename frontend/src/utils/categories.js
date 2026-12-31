import { useMemo } from 'react'
import { useSite } from '../site/useSite.js'
import {
  Briefcase, Clapperboard, Cpu, Ellipsis, Film, Gamepad2, GraduationCap, Music, Palette, PawPrint,
  Plane, Sofa, Sparkles, Trophy, Wallet, Wrench,
} from 'lucide-react'

// Values match the server's Category enum: [value, label, icon]
export const CATEGORIES = [
  ['GAMING', 'Gaming', Gamepad2],
  ['MUSIC', 'Music', Music],
  ['TECH', 'Technology', Cpu],
  ['EDUCATION', 'Education', GraduationCap],
  ['ENTERTAINMENT', 'Entertainment', Clapperboard],
  ['SPORTS', 'Sports', Trophy],
  ['TOURISM', 'Travel', Plane],
  ['MOVIES', 'Movies', Film],
  ['HOME_LIFESTYLE', 'Home & Lifestyle', Sofa],
  ['ART', 'Art', Palette],
  ['BUSINESS', 'Business', Briefcase],
  ['WORKSHOP', 'Workshop', Wrench],
  ['BEAUTY', 'Beauty', Sparkles],
  ['PETS', 'Pets', PawPrint],
  ['FINANCE', 'Finance', Wallet],
  ['OTHER', 'Other', Ellipsis],
]

/** How many categories are shown as chips; the rest are under "More". */
export const MAIN_CATEGORIES = 7

export const categoryLabel = (value) => CATEGORIES.find(([key]) => key === value)?.[1] ?? 'Other'

/** The categories with the names an admin chose, without the ones an admin hid. */
export function useCategories() {
  const { saved } = useSite()
  return useMemo(() => {
    const config = new Map((saved?.categories ?? []).map((item) => [item.value, item]))
    return CATEGORIES.filter(([value]) => !config.get(value)?.hidden).map(([value, label, Icon]) => [value, config.get(value)?.label || label, Icon])
  }, [saved])
}

/** Like categoryLabel, with the names an admin chose. */
export function useCategoryLabel() {
  const { saved } = useSite()
  return (value) => saved?.categories?.find((item) => item.value === value)?.label || categoryLabel(value)
}

/** The category chosen in the address bar; '' means all. */
export function readCategory(params) {
  const value = params.get('category')
  return CATEGORIES.some(([key]) => key === value) ? value : ''
}
