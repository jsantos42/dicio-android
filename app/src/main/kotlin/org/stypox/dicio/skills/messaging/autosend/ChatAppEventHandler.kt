package org.stypox.dicio.skills.messaging.autosend

/**
 * Handles an accessibility event of [eventPackage]. Unless a live send is pending for that
 * package, nothing is read and nothing is done; otherwise the window is read, [decideAutoSend]
 * decides and the action is performed. The pending send moves on or is removed before acting on
 * the window, so that the text is typed and send is clicked at most once.
 *
 * @param window reads the window the event belongs to, if it is still available
 * @return the action performed, or null if the event was ignored
 */
fun handleChatAppEvent(
    eventPackage: String?,
    nowMillis: Long,
    window: () -> ScreenNode?,
    isDeviceLocked: () -> Boolean,
): AutoSendAction? {
    val pending = PendingAutoSends.current()
    if (pending == null || eventPackage != pending.app.packageName) {
        return null
    }
    if (!pending.isLiveAt(nowMillis)) {
        PendingAutoSends.remove(pending)
        return AutoSendAction.Disarm(DisarmReason.EXPIRED)
    }

    val screen = findChatScreen(window() ?: return null, pending.app.screenSpec)
    val action = decideAutoSend(pending, nowMillis, isDeviceLocked(), screen)
    perform(action, pending, screen)
    return action
}

private fun perform(action: AutoSendAction, pending: PendingAutoSend, screen: FoundChatScreen) {
    when (action) {
        AutoSendAction.Wait -> Unit
        AutoSendAction.SetText -> if (PendingAutoSends.markTextTyped(pending)) {
            screen.input?.setText(pending.text)
        }
        AutoSendAction.ClickSend -> if (PendingAutoSends.remove(pending)) {
            screen.sendButton?.click()
        }
        is AutoSendAction.Disarm -> PendingAutoSends.remove(pending)
    }
}
