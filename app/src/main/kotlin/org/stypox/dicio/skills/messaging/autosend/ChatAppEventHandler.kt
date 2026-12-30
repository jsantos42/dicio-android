package org.stypox.dicio.skills.messaging.autosend

/**
 * An accessibility event, limited to what [handleChatAppEvent] needs.
 *
 * @param opensWindow whether the app showed a new window (`TYPE_WINDOW_STATE_CHANGED`), rather
 * than changing the content of the current one
 */
data class ChatAppEvent(
    val packageName: String?,
    val opensWindow: Boolean,
)

/**
 * Handles an accessibility [event]. Unless a live send is pending for the event's package, nothing
 * is read and nothing is done; otherwise the window is read, [decideAutoSend] decides and the
 * action is performed. The pending send moves on or is removed before acting on the window, so
 * that the text is typed and send is clicked at most once.
 *
 * @param window reads the window the event belongs to, if it is still available
 * @return the action performed, which is [DisarmReason.CLICK_FAILED] if the send button refused
 * the click, or null if the event was ignored
 */
fun handleChatAppEvent(
    event: ChatAppEvent,
    nowMillis: Long,
    window: () -> ScreenNode?,
    isDeviceLocked: () -> Boolean,
): AutoSendAction? {
    val armed = PendingAutoSends.current()
    if (armed == null || event.packageName != armed.app.packageName) {
        return null
    }
    if (!armed.isLiveAt(nowMillis)) {
        expire(armed, window)
        return AutoSendAction.Disarm(DisarmReason.EXPIRED)
    }

    val pending = if (event.opensWindow) PendingAutoSends.markChatOpened(armed) else armed
    val screen = chatScreenOf(window() ?: return null, pending.app)
    val action = decideAutoSend(pending, nowMillis, isDeviceLocked(), screen)
    return perform(action, pending, screen)
}

/**
 * Disarms the pending send if it has expired, for when the chat app sends no more events.
 *
 * @param window reads the active window, if available
 * @return whether a pending send expired and was disarmed
 */
fun expirePendingAutoSend(nowMillis: Long, window: () -> ScreenNode?): Boolean {
    val pending = PendingAutoSends.current()
    if (pending == null || pending.isLiveAt(nowMillis)) {
        return false
    }
    return expire(pending, window)
}

/**
 * @return whether [pending] was still armed and is now disarmed
 */
private fun expire(pending: PendingAutoSend, window: () -> ScreenNode?): Boolean {
    if (!PendingAutoSends.remove(pending)) {
        return false
    }
    // the window is read only if there may be typed text to clear
    if (pending.state == PendingAutoSendState.TEXT_TYPED) {
        window()?.let { clearTypedText(pending, chatScreenOf(it, pending.app)) }
    }
    return true
}

// another app's window, e.g. while the chat app starts, is not searched at all
private fun chatScreenOf(root: ScreenNode, app: ChatApp): FoundChatScreen =
    if (root.packageName == app.packageName) {
        findChatScreen(root, app.screenSpec)
    } else {
        FoundChatScreen(root.packageName, titleTexts = emptyList(), input = null, sendButton = null)
    }

private fun perform(
    action: AutoSendAction,
    pending: PendingAutoSend,
    screen: FoundChatScreen,
): AutoSendAction {
    when (action) {
        AutoSendAction.Wait -> Unit
        AutoSendAction.SetText -> if (PendingAutoSends.markTextTyped(pending)) {
            screen.input?.setText(pending.text)
        }
        AutoSendAction.ClickSend -> if (PendingAutoSends.remove(pending)
            && screen.sendButton?.click() != true
        ) {
            return AutoSendAction.Disarm(DisarmReason.CLICK_FAILED)
        }
        is AutoSendAction.Disarm -> if (PendingAutoSends.remove(pending)) {
            clearTypedText(pending, screen)
        }
    }
    return action
}

private fun clearTypedText(pending: PendingAutoSend, screen: FoundChatScreen) {
    if (holdsOnlyTypedText(pending, screen)) {
        screen.input?.setText("")
    }
}
