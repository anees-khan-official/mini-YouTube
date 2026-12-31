import { createContext, useContext } from 'react'

export const PermissionsContext = createContext(null)

/**
 * What the server says the person on this page may do. The rules live in the backend; this only reads them.
 * { ready, can(action), gate(action), guestAccounts }
 * gate gives 'allow' (show it), 'login' (a visitor: show it, the click leads to the login page) or
 * 'hide' (an account that is not allowed: nothing to show).
 */
export const usePermissions = () => useContext(PermissionsContext)
