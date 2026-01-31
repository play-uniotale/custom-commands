package uniocustomcommands.ui

import com.github.ssquadteam.talelib.ui.command.dsl
import com.github.ssquadteam.talelib.ui.event.parseEventData
import com.github.ssquadteam.talelib.ui.event.dsl
import com.github.ssquadteam.talelib.inventory.getPlayerComponent
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime
import com.hypixel.hytale.protocol.packets.interface_.OpenChatWithCommand
import com.hypixel.hytale.server.core.command.system.AbstractCommand
import com.hypixel.hytale.server.core.command.system.CommandManager
import com.hypixel.hytale.server.core.command.system.CommandOwner
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage
import com.hypixel.hytale.server.core.ui.builder.EventData
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import uniocustomcommands.UnioCustomCommands

class CommandsPage(
    private val plugin: UnioCustomCommands,
    private val playerRef: PlayerRef,
    private var selectedCategory: String? = null
) : CustomUIPage(playerRef, CustomPageLifetime.CanDismiss) {

    override fun build(
        ref: Ref<EntityStore>,
        builder: UICommandBuilder,
        eventBuilder: UIEventBuilder,
        store: Store<EntityStore>
    ) {
        builder.append(UI_PATH)
        buildLists(builder, eventBuilder)
    }

    override fun handleDataEvent(ref: Ref<EntityStore>, store: Store<EntityStore>, rawData: String) {
        val event = parseEventData(rawData)
        plugin.info("Commands UI event: action='${event.action}' raw='${rawData}'")
        when (event.action) {
            "SelectCategory" -> {
                val category = event.get("Category")?.lowercase()
                if (!category.isNullOrBlank()) {
                    selectedCategory = category
                    plugin.openCommandsPage(playerRef, selectedCategory)
                }
            }
            "ExecuteCommand" -> {
                val command = event.get("Command")?.trim().orEmpty()
                if (command.isNotBlank()) {
                    val withSlash = if (command.startsWith("/")) command else "/$command"
                    playerRef.packetHandler.write(OpenChatWithCommand(withSlash))
                }
            }
        }
    }

    private fun buildLists(builder: UICommandBuilder, eventBuilder: UIEventBuilder) {
        val player = playerRef.getPlayerComponent() ?: return
        val index = buildCommandMap(player)
        val categories = index.categoryLabels.keys.sorted()
        if (selectedCategory == null || selectedCategory !in index.entriesByCategory) {
            selectedCategory = categories.firstOrNull()
        }
        val entries = index.entriesByCategory[selectedCategory].orEmpty()

        builder.dsl {
            clear("CategoryList")
            clear("CommandList")
            val label = selectedCategory?.let { index.categoryLabels[it] } ?: "Commands"
            text("SelectedCategoryLabel", label)
            text("CategorySummaryLabel", buildCategorySummary(label, entries))
        }

        categories.forEachIndexed { idx, categoryKey ->
            builder.dsl {
                appendTo("CategoryList", CATEGORY_ROW_UI_PATH)
                val label = index.categoryLabels[categoryKey] ?: categoryKey
                set("#CategoryList[$idx] #CategoryLabel.Text", label)
            }

            eventBuilder.addEventBinding(
                com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType.Activating,
                "#CategoryList[$idx] #CategoryButton",
                EventData().append("Action", "SelectCategory").append("Category", categoryKey),
                false
            )
        }

        val grouped = entries.groupBy { it.subcategory ?: it.category }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)

        val perRow = 3
        var rowIndex = 0
        grouped.forEach { (_, subEntries) ->
            subEntries.chunked(perRow).forEach { row ->
                builder.dsl {
                    appendTo("CommandList", COMMAND_ROW_UI_PATH)
                    set("#CommandList[$rowIndex] #CommandButton1.Visible", false)
                    set("#CommandList[$rowIndex] #CommandButton2.Visible", false)
                }

                row.forEachIndexed { colIndex, entry ->
                    val suffix = colIndex.toString()
                    builder.dsl {
                        set("#CommandList[$rowIndex] #CommandButton$suffix.Visible", true)
                        set("#CommandList[$rowIndex] #CommandLabel$suffix.Text", "/${entry.fullName}")
                        set("#CommandList[$rowIndex] #DescriptionLabel$suffix.Text", formatDescription(entry.description))
                    }
                    eventBuilder.addEventBinding(
                        com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType.Activating,
                        "#CommandList[$rowIndex] #CommandButton$suffix",
                        EventData().append("Action", "ExecuteCommand").append("Command", entry.fullName),
                        false
                    )
                }
                rowIndex++
            }
        }
    }

    private fun buildCommandMap(
        sender: com.hypixel.hytale.server.core.command.system.CommandSender
    ): CommandIndex {
        val registration = CommandManager.get().commandRegistration.values
        val topLevel = registration
            .filter { it.countParents() == 0 }
            .distinctBy { it.name?.lowercase() ?: "" }

        val aliasNames = mutableSetOf<String>()
        topLevel.forEach { cmd -> collectAliasNames(cmd, aliasNames) }

        val result = mutableMapOf<String, MutableList<CommandEntry>>()
        val labels = mutableMapOf<String, String>()
        val seen = mutableSetOf<String>()

        topLevel.forEach { cmd ->
            collectCommands(cmd, "", result, labels, seen, sender, aliasNames)
        }

        val sorted = applyAliasOverrides(result, labels)
        return CommandIndex(labels, sorted)
    }

    private fun collectCommands(
        command: AbstractCommand,
        prefix: String,
        map: MutableMap<String, MutableList<CommandEntry>>,
        labels: MutableMap<String, String>,
        seen: MutableSet<String>,
        sender: com.hypixel.hytale.server.core.command.system.CommandSender,
        aliasNames: Set<String>
    ) {
        if (!command.hasPermission(sender)) return
        if (command.isVariant) return

        val name = command.name?.lowercase() ?: return
        if (aliasNames.contains(name)) return
        val fullName = if (prefix.isBlank()) name else "$prefix $name"
        if (seen.add(fullName)) {
            val permission = command.permission
            val owner = command.owner
            val pathInfo = buildPath(fullName, permission, owner)
            val description = command.description?.takeIf { it.isNotBlank() } ?: "No description."
            if (!shouldSkipDescription(description)) {
                val categoryKey = pathInfo.category.lowercase()
                labels.putIfAbsent(categoryKey, pathInfo.category)
                map.getOrPut(categoryKey) { mutableListOf() }
                    .add(
                        CommandEntry(
                            fullName = fullName,
                            description = description,
                            category = categoryKey,
                            subcategory = pathInfo.subcategory
                        )
                    )
            }
        }

        command.subCommands.values
            .sortedBy { it.name?.lowercase() ?: "" }
            .forEach { sub ->
                collectCommands(sub, fullName, map, labels, seen, sender, aliasNames)
            }
    }

    private data class CommandEntry(
        val fullName: String,
        val description: String,
        val category: String,
        val subcategory: String?
    )

    companion object {
        private const val UI_PATH = "commands.ui"
        private const val CATEGORY_ROW_UI_PATH = "commands_category_row.ui"
        private const val COMMAND_ROW_UI_PATH = "commands_row.ui"
        private const val SECTION_HEADER_UI_PATH = "commands_section_header.ui"
    }

    private data class PathInfo(
        val category: String,
        val subcategory: String?
    )

    private data class CommandIndex(
        val categoryLabels: Map<String, String>,
        val entriesByCategory: Map<String, List<CommandEntry>>
    )

    private fun collectAliasNames(command: AbstractCommand, out: MutableSet<String>) {
        val ownerName = command.owner?.name?.lowercase().orEmpty()
        if (ownerName != "unio:ucc") {
            command.aliases
                .map { it.lowercase() }
                .forEach { out.add(it) }
        }
        command.subCommands.values.forEach { sub -> collectAliasNames(sub, out) }
    }

    private fun applyAliasOverrides(
        map: MutableMap<String, MutableList<CommandEntry>>,
        labels: MutableMap<String, String>
    ): Map<String, List<CommandEntry>> {
        val byFullName = mutableMapOf<String, CommandEntry>()
        map.values.flatten().forEach { entry ->
            byFullName[normalizeCommand(entry.fullName)] = entry
        }

        val aliasEntries = mutableListOf<CommandEntry>()
        plugin.aliasConfig.aliases.forEach { (aliasKey, aliasData) ->
            val target = normalizeCommand(aliasData.command)
            val targetEntry = byFullName[target]
            val category = targetEntry?.category ?: mapOwnerToCategory("", aliasKey, null).lowercase()
            val subcategory = targetEntry?.subcategory
            val description = when {
                targetEntry != null -> targetEntry.description
                aliasData.description.isNotBlank() -> aliasData.description
                else -> "No description."
            }
            val aliasEntry = CommandEntry(
                fullName = aliasKey,
                description = description,
                category = category,
                subcategory = subcategory
            )
            aliasEntries.add(aliasEntry)
            // Remove original target from output if alias exists
            if (targetEntry != null) {
                map[targetEntry.category]?.removeIf { normalizeCommand(it.fullName) == target }
            }
        }

        aliasEntries.forEach { entry ->
            labels.putIfAbsent(entry.category, entry.category.uppercase())
            map.getOrPut(entry.category) { mutableListOf() }.add(entry)
        }

        return map.mapValues { (_, list) ->
            list.sortedBy { it.fullName }
        }
    }

    private fun normalizeCommand(command: String): String {
        return command.trim().removePrefix("/").lowercase().replace(Regex("\\s+"), " ")
    }

    private fun buildPath(fullName: String, permission: String?, owner: CommandOwner?): PathInfo {
        val ownerName = owner?.name?.trim().orEmpty()
        if (permission != null) {
            val cleaned = permission.lowercase().trim()
            if (cleaned.startsWith("server.commands.")) {
                val segments = cleaned.removePrefix("server.commands.").split(".").filter { it.isNotBlank() }
                val subcategory = segments.firstOrNull()
                return PathInfo("Hytale", subcategory ?: "General")
            }
        }

        val category = mapOwnerToCategory(ownerName, fullName, permission)
        val subcategory = if (ownerName.isNotBlank()) shortOwnerName(ownerName) else fullName.substringBefore(" ").lowercase()
        return PathInfo(category, subcategory)
    }

    private fun mapOwnerToCategory(ownerName: String, fullName: String, permission: String?): String {
        val lowerOwner = ownerName.lowercase()
        val lowerFull = fullName.lowercase()
        val lowerPerm = permission?.lowercase().orEmpty()
        return when {
            lowerOwner.contains("economy") || lowerFull.contains("money") || lowerFull.contains("pay") || lowerPerm.contains("economy") ->
                "Economy"
            lowerOwner.contains("island") || lowerFull.startsWith("island") || lowerFull.startsWith("is") ->
                "Island"
            lowerOwner.contains("shop") || lowerFull.contains("shop") || lowerFull.contains("loja") ->
                "Shop"
            lowerOwner.contains("server") || lowerPerm.contains("server") || lowerFull.contains("server") ->
                "Server Transfer"
            lowerOwner.contains("party") || lowerFull.contains("party") ->
                "Party"
            shortOwnerName(ownerName).equals("ucc", ignoreCase = true) ->
                "UnioCustomCommands"
            lowerOwner.isNotBlank() -> shortOwnerName(ownerName)
            else -> "Other"
        }
    }

    private fun shortOwnerName(ownerName: String): String {
        val trimmed = ownerName.trim()
        val lastColon = trimmed.lastIndexOf(':')
        return if (lastColon >= 0 && lastColon + 1 < trimmed.length) {
            trimmed.substring(lastColon + 1)
        } else {
            trimmed
        }
    }

    private fun buildCategorySummary(label: String, entries: List<CommandEntry>): String {
        val count = entries.size
        return when (label.lowercase()) {
            "economy" -> "Economy related commands ($count)."
            "island" -> "Island related commands ($count)."
            "shop" -> "Shop related commands ($count)."
            "server transfer" -> "Server transfer commands ($count)."
            "hytale" -> "Built-in Hytale commands ($count)."
            "uniocustomcommands" -> "Commands to use Unio Custom Commands."
            "objectives" -> "Objective and progress related commands ($count)."
            "npc" -> "NPC related commands ($count)."
            "buildertools" -> "Builder tools related commands ($count)."
            "commandmacro" -> "Command macro utilities ($count)."
            "fluid" -> "Fluid system commands ($count)."
            "mounts" -> "Mount and riding commands ($count)."
            "instances" -> "Instance management commands ($count)."
            "universe" -> "Universe management commands ($count)."
            else -> "Commands under $label ($count)."
        }
    }

    private fun formatDescription(description: String): String {
        val cleaned = description.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return cleaned
        val maxPerLine = 36
        val maxTotal = maxPerLine * 2
        val clipped = if (cleaned.length <= maxTotal) cleaned else cleaned.take(maxTotal - 3).trimEnd() + "..."
        val breakAt = clipped.indexOf(' ', maxPerLine).let { idx ->
            if (idx in 1 until clipped.length - 1) idx else maxPerLine
        }
        return if (clipped.length > maxPerLine) {
            val first = clipped.take(breakAt).trimEnd()
            val second = clipped.drop(breakAt).trimStart()
            "$first\n$second"
        } else {
            clipped
        }
    }

    private fun shouldSkipDescription(description: String): Boolean {
        val normalized = description.trim()
        if (normalized.isBlank()) return false
        if (!normalized.contains(".desc", ignoreCase = true)) return false
        return normalized.all { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }
    }
}
