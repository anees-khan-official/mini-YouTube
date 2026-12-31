import {
  CircleQuestionMark, Clapperboard, Clock, Cpu, Download, Flame, Gamepad2, History, House, ListVideo, MessageSquareWarning,
  Music, Settings, ShieldCheck, SquarePlay, ThumbsUp, Trophy, UserRound, Zap,
} from 'lucide-react'
import { isInstalled } from '../utils/install.js'
import { SubscriptionsIcon } from './icons.jsx'

// The menu of the sidebar and of the "You" page on phones; adminOnly links are hidden from others,
// webOnly ones inside the installed app
/** Only for admins, and first in the menu so it is easy to find. */
export const ADMIN_LINK = { to: '/admin', label: 'Admin Panel', icon: ShieldCheck }

export const MAIN_LINKS = [
  { to: '/', label: 'Home', icon: House },
  { to: '/shorts', label: 'Shorts', icon: Zap },
  { to: '/subscriptions', label: 'Subscriptions', icon: SubscriptionsIcon },
  { to: '/you', label: 'You', icon: UserRound },
]

export const LINK_GROUPS = [
  {
    title: 'Library',
    links: [
      { to: '/history', label: 'History', icon: History },
      { to: '/my-videos', label: 'Your Videos', icon: SquarePlay },
      { to: '/playlists', label: 'Playlists', icon: ListVideo },
      { to: '/watch-later', label: 'Watch Later', icon: Clock },
      { to: '/liked', label: 'Liked Videos', icon: ThumbsUp },
    ],
  },
  {
    title: 'Explore More',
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
      { to: '/install', label: 'Install App', icon: Download, webOnly: true },
      { to: '/help', label: 'Help', icon: CircleQuestionMark },
      { to: '/feedback', label: 'Send Feedback', icon: MessageSquareWarning, action: 'REPORT' },
    ],
  },
]

/** The main links; an admin gets the Admin Panel on top. */
export const mainLinksFor = (user) => (user?.role === 'ADMIN' ? [ADMIN_LINK, ...MAIN_LINKS] : MAIN_LINKS)

/** gate tells, per action, whether the server allows it (see usePermissions); a link that needs a refused action is left out. */
export const linksFor = (group, user, gate) => group.links.filter((link) => (!link.adminOnly || user?.role === 'ADMIN')
  && !(link.webOnly && isInstalled())
  && !(link.action && gate?.(link.action) === 'hide'))

/** The category links differ only by their query, which NavLink does not compare. */
export function isCurrent(to, location) {
  const [path, query] = to.split('?')
  // a single short or playlist is still its section
  const inside = (path === '/shorts' || path === '/playlists' || path === '/admin') && location.pathname.startsWith(`${path}/`)
  if (location.pathname !== path && !inside) return false
  const params = new URLSearchParams(location.search)
  if (query) return params.get('category') === new URLSearchParams(query).get('category')
  return path !== '/' || (!params.get('category') && !params.get('q'))
}
