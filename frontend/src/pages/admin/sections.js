import {
  Bell, CircleQuestionMark, Clapperboard, FileClock, Flag, Globe, KeyRound, LayoutDashboard, ListVideo, Mail, Megaphone,
  MessageSquare, Sparkles, Tag, TicketCheck, TrendingUp, UserCheck, UserCog, UserX, Users, Eye, ChartColumn, FileChartColumn,
} from 'lucide-react'

/** The menu of the admin panel: groups with their pages. The page of each id is in Admin.jsx. */
export const ADMIN_GROUPS = [
  { title: 'Overview', sections: [{ id: 'dashboard', power: 'VIEW', label: 'Dashboard', icon: LayoutDashboard }] },
  {
    title: 'Content Management',
    sections: [
      { id: 'videos', power: 'MODERATE', label: 'Video Management', icon: Clapperboard },
      { id: 'categories', power: 'SITE', label: 'Category Management', icon: Tag },
      { id: 'comments', power: 'MODERATE', label: 'Comments Management', icon: MessageSquare },
      { id: 'playlists', power: 'MODERATE', label: 'Playlist Management', icon: ListVideo },
      { id: 'reported', power: 'MODERATE', label: 'Reported Content', icon: Flag },
    ],
  },
  {
    title: 'User Management',
    sections: [
      { id: 'users', power: 'USERS', label: 'All Users', icon: Users },
      { id: 'active-users', power: 'USERS', label: 'Active Users', icon: UserCheck },
      { id: 'blocked-users', power: 'USERS', label: 'Blocked Users', icon: UserX },
    ],
  },
  {
    title: 'Analytics & Reports',
    sections: [
      { id: 'analytics', power: 'VIEW', label: 'Analytics', icon: ChartColumn },
      { id: 'video-views', power: 'VIEW', label: 'Video Views', icon: Eye },
      { id: 'trending', power: 'VIEW', label: 'Trending Videos', icon: TrendingUp },
      { id: 'reports', power: 'VIEW', label: 'Reports', icon: FileChartColumn },
    ],
  },
  {
    title: 'Help & Support',
    sections: [
      { id: 'tickets', power: 'VIEW', label: 'Support Tickets', icon: TicketCheck },
      { id: 'faq', power: 'SITE', label: 'FAQ Management', icon: CircleQuestionMark },
      { id: 'assistant', power: 'SITE', label: 'AI Assistant Management', icon: Sparkles },
      { id: 'messages', power: 'VIEW', label: 'Contact Messages', icon: Mail },
    ],
  },
  {
    title: 'System Settings',
    sections: [
      { id: 'notifications', power: 'SITE', label: 'Notifications', icon: Bell },
      { id: 'announcements', power: 'SITE', label: 'Announcements', icon: Megaphone },
      { id: 'website', power: 'SITE', label: 'Website Settings', icon: Globe },
      { id: 'roles', power: 'ROLES', label: 'Roles & Permissions', icon: KeyRound },
      { id: 'logs', power: 'VIEW', label: 'Activity Logs', icon: FileClock },
      { id: 'profile', power: 'ROLES', label: 'Admin Profile', icon: UserCog },
    ],
  },
]

export const ALL_SECTIONS = ADMIN_GROUPS.flatMap((group) => group.sections)
/** The pages this account may use, from its powers (see /admin/powers). */
export const sectionsFor = (powers) => ALL_SECTIONS.filter((section) => powers.includes(section.power))
export const adminPath = (id) => (id === 'dashboard' ? '/admin' : `/admin/${id}`)

