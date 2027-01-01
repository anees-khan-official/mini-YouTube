import { useCallback, useEffect, useMemo, useState } from 'react'
import api from '../api/client.js'
import { DEFAULT_SITE } from './defaults.js'
import { SiteContext } from './useSite.js'

/**
 * What an admin edited, over the built-in texts: a part that was never edited stays as it was built.
 * Who may do what is not decided here: the server answers that (see PermissionsProvider).
 */
function merge(saved) {
  return {
    siteName: saved?.siteName ?? DEFAULT_SITE.siteName,
    hero: {
      title1: saved?.hero?.title1 ?? DEFAULT_SITE.hero.title1,
      title2: saved?.hero?.title2 ?? DEFAULT_SITE.hero.title2,
      tagline: saved?.hero?.tagline ?? DEFAULT_SITE.hero.tagline,
      buttonText: saved?.hero?.buttonText ?? DEFAULT_SITE.hero.buttonText,
    },
    faqs: saved?.faqs ?? DEFAULT_SITE.faqs,
    guide: saved?.guide ?? DEFAULT_SITE.guide,
    registrationOpen: saved?.settings?.registrationOpen ?? true,
  }
}

/**
 * Loads the editable texts when the website opens, and again whenever the tab comes back into view,
 * so a change an admin saved reaches everyone who opens or returns to the page.
 */
export default function SiteProvider({ children }) {
  const [saved, setSaved] = useState(null)
  const [ready, setReady] = useState(false)

  const reload = useCallback(() => api.get('/site-content')
    .then((response) => setSaved(response.data))
    // offline or a server problem: keep what is shown, or the built-in texts
    .catch(() => {})
    .finally(() => setReady(true)), [])

  useEffect(() => {
    reload()
    const comeBack = () => document.visibilityState === 'visible' && reload()
    document.addEventListener('visibilitychange', comeBack)
    return () => document.removeEventListener('visibilitychange', comeBack)
  }, [reload])

  const site = useMemo(() => merge(saved), [saved])
  useEffect(() => {
    document.title = site.siteName
    // the name an iPhone gives the icon when "Add to Home Screen" is pressed; the name of Android
    // and computers comes from the manifest, which the server makes from the same website name
    document.querySelector('meta[name="apple-mobile-web-app-title"]')?.setAttribute('content', site.siteName)
  }, [site.siteName])

  const value = useMemo(() => ({ site, ready, saved, setSaved, reload }), [site, ready, saved, reload])
  return <SiteContext value={value}>{children}</SiteContext>
}
