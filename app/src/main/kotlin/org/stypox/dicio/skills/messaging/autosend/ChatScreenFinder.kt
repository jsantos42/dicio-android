package org.stypox.dicio.skills.messaging.autosend

import org.stypox.dicio.skills.messaging.normalizedWords

/**
 * How many nodes of a window are looked at, at most, so that a huge window cannot stall the
 * accessibility service.
 */
const val MAX_SCANNED_NODES = 1500

private val NORMALIZED_SEND_BUTTON_LABELS = SEND_BUTTON_LABELS.map(::normalizedLabel).toSet()

/**
 * The parts of a chat screen found in a window, with the nodes to act on.
 */
class FoundChatScreen(
    override val packageName: String?,
    override val titleTexts: List<String>,
    val input: ScreenNode?,
    val sendButton: ScreenNode?,
) : ChatScreen {
    override val inputText: String? get() = input?.let { it.text.orEmpty() }
    override val hasSendButton: Boolean get() = sendButton != null
}

/**
 * Finds the parts of the chat screen described by [spec] in the window under [root]. A part that
 * matches more than one node is ambiguous and taken as not found.
 */
fun findChatScreen(root: ScreenNode, spec: AppScreenSpec): FoundChatScreen {
    val nodes = nodesUnder(root).filter { it.isVisibleToUser }
    return FoundChatScreen(
        packageName = root.packageName,
        titleTexts = findTitleTexts(root, nodes, spec),
        input = findInput(nodes, spec),
        sendButton = findSendButton(nodes, spec),
    )
}

fun isSendButtonLabel(label: String): Boolean =
    normalizedLabel(label) in NORMALIZED_SEND_BUTTON_LABELS

private fun normalizedLabel(label: String): String =
    normalizedWords(label).joinToString(" ")

/**
 * The nodes under [root], [root] included, breadth first and at most [MAX_SCANNED_NODES].
 */
private fun nodesUnder(root: ScreenNode): List<ScreenNode> {
    val nodes = mutableListOf(root)
    var next = 0
    while (next < nodes.size && nodes.size < MAX_SCANNED_NODES) {
        nodes.addAll(nodes[next].children.take(MAX_SCANNED_NODES - nodes.size))
        next += 1
    }
    return nodes
}

private fun findInput(nodes: List<ScreenNode>, spec: AppScreenSpec): ScreenNode? {
    val editTexts = nodes.filter { it.isEditable }
    return editTexts.singleOrNull { it.viewId in spec.inputIds }
        ?: editTexts.filter { it.className == EDIT_TEXT_CLASS }.let { candidates ->
            candidates.singleOrNull() ?: candidates.singleOrNull { it.isFocused }
        }
}

private fun findSendButton(nodes: List<ScreenNode>, spec: AppScreenSpec): ScreenNode? {
    val buttons = nodes.filter { it.isClickable }
    return buttons.singleOrNull { it.viewId in spec.sendButtonIds }
        ?: buttons.singleOrNull { button -> button.contentDescription?.let(::isSendButtonLabel) == true }
}

private fun findTitleTexts(
    root: ScreenNode,
    nodes: List<ScreenNode>,
    spec: AppScreenSpec,
): List<String> = when {
    spec.toolbarIds.isNotEmpty() -> titleTextsInToolbar(nodes, spec)
    spec.titlesInTopBar -> textsInTopBar(root, nodes)
    else -> textsOf(nodes.filter { it.viewId in spec.titleIds })
}

private fun titleTextsInToolbar(nodes: List<ScreenNode>, spec: AppScreenSpec): List<String> {
    val toolbar = nodes.singleOrNull { it.viewId in spec.toolbarIds } ?: return emptyList()
    val toolbarTexts = nodesUnder(toolbar).filter { it.isVisibleToUser && !it.text.isNullOrBlank() }
    return textsOf(toolbarTexts.filter { it.viewId in spec.titleIds })
        .ifEmpty { textsOf(toolbarTexts.take(1)) }
}

private fun textsInTopBar(root: ScreenNode, nodes: List<ScreenNode>): List<String> {
    val topBarBottom = root.top + (root.bottom - root.top) * TOP_BAR_HEIGHT_FRACTION
    return nodes
        .filter { it !== root && it.bottom <= topBarBottom }
        .flatMap { listOfNotNull(it.text, it.contentDescription) }
        .filter { it.isNotBlank() }
}

private fun textsOf(nodes: List<ScreenNode>): List<String> =
    nodes.mapNotNull { it.text }.filter { it.isNotBlank() }
