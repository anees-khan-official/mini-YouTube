import { createContext, useContext } from 'react'

export const SiteContext = createContext(null)

/** { site, ready, saved, setSaved, reload }: site is what to show, with the built-in text where nothing was edited. */
export const useSite = () => useContext(SiteContext)
