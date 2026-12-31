/** Lets any page open the assistant in the corner. */
export const OPEN_ASSISTANT = 'open-assistant'

export const openAssistant = () => window.dispatchEvent(new Event(OPEN_ASSISTANT))

