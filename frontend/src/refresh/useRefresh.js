import { createContext, useContext } from 'react'

export const RefreshContext = createContext({ version: 0, track: () => {}, refresh: () => {} })

export const useRefresh = () => useContext(RefreshContext)
