import {
  CircleQuestionMark, Clapperboard, Clock, Cpu, Flame, Gamepad2, History, House, MessageSquareWarning,
  Music, Settings, SquarePlay, ThumbsUp, Trophy, Zap,
} from 'lucide-react'
import { SubscriptionsIcon } from './icons.jsx'

// The menu of the sidebar and of the "You" page on phones
export const MAIN_LINKS = [
  { to: '/', label: 'Home', icon: House },
  { to: '/shorts', label: 'Shorts', icon: Zap },
  { to: '/subscriptions', label: 'Subscriptions', icon: SubscriptionsIcon },
]

export const LINK_GROUPS = [
  {
    title: 'You',
    links: [
      { to: '/history', label: 'History', icon: History },
      { to: '/my-videos', label: 'Your Videos', icon: SquarePlay },
      { to: '/watch-later', label: 'Watch Later', icon: Clock },
      { to: '/liked', label: 'Liked Videos', icon: ThumbsUp },
    ],
  },
  {
    title: 'Explore',
    links: [
      { to: '/trending', label: 'Trending', icon: Flame },
      { to: '/?category=MUSIC', label: 'Music', icon: Music },
      { to: '/?category=GAMING', label: 'Gaming', icon: Gamepad2 },
      { to: '/?category=MOVIES', label: 'Movies', icon: Clapperboard },
      { to: '/?category=TECH', label: 'Tech', icon: Cpu },
      { to: '/?category=SPORTS', label: 'Sports', icon: Trophy },
    ],
  },
  {
    title: 'More',
    links: [
      { to: '/settings', label: 'Settings', icon: Settings },
      { to: '/help', label: 'Help', icon: CircleQuestionMark },
      { to: '/feedback', label: 'Send Feedback', icon: MessageSquareWarning },
    ],
  },
]

/** The category links differ only by their query, which NavLink does not compare. */
export function isCurrent(to, location) {
  const [path, query] = to.split('?')
  // a single short is still the Shorts page
  if (location.pathname !== path && !(path === '/shorts' && location.pathname.startsWith('/shorts/'))) return false
  const params = new URLSearchParams(location.search)
  if (query) return params.get('category') === new URLSearchParams(query).get('category')
  return path !== '/' || (!params.get('category') && !params.get('q'))
}
