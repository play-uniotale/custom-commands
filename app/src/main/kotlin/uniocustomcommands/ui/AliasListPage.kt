package uniocustomcommands.ui

import com.github.ssquadteam.talelib.ui.command.dsl
import com.github.ssquadteam.talelib.ui.event.parseEventData
import com.github.ssquadteam.talelib.ui.event.dsl
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage
import com.hypixel.hytale.server.core.ui.builder.EventData
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import uniocustomcommands.UnioCustomCommands

class AliasListPage(
    private val plugin: UnioCustomCommands,
    private val playerRef: PlayerRef,
    private var searchQuery: String = "",
    private var selectedAlias: String? = null
) : CustomUIPage(playerRef, CustomPageLifetime.CanDismiss) {

    override fun build(
        ref: Ref<EntityStore>,
        builder: UICommandBuilder,
        eventBuilder: UIEventBuilder,
        store: Store<EntityStore>
    ) {
        builder.append(UI_PATH)
        buildList(builder, eventBuilder)
    }

    override fun handleDataEvent(ref: Ref<EntityStore>, store: Store<EntityStore>, rawData: String) {
        val event = parseEventData(rawData)
        when (event.action) {
            "Search" -> {
                searchQuery = event.value?.trim().orEmpty()
                plugin.openAliasList(playerRef, searchQuery, selectedAlias)
            }
            "Add" -> {
                plugin.openAliasEdit(playerRef, null)
            }
            "Remove" -> {
                val alias = selectedAlias
                if (alias == null) {
                    plugin.sendPlayerMessage(playerRef, "Select an alias to remove.")
                } else {
                    if (plugin.removeAlias(alias)) {
                        plugin.sendPlayerMessage(playerRef, "Removed alias /$alias")
                    } else {
                        plugin.sendPlayerMessage(playerRef, "Alias /$alias not found.")
                    }
                    selectedAlias = null
                    plugin.openAliasList(playerRef, searchQuery, null)
                }
            }
            "Select" -> {
                val alias = event.get("Alias")?.lowercase()
                if (!alias.isNullOrBlank()) {
                    selectedAlias = alias
                    plugin.openAliasList(playerRef, searchQuery, selectedAlias)
                }
            }
            "Edit" -> {
                val alias = event.get("Alias")?.lowercase()
                if (!alias.isNullOrBlank()) {
                    plugin.openAliasEdit(playerRef, alias)
                }
            }
        }
    }

    private fun buildList(builder: UICommandBuilder, eventBuilder: UIEventBuilder) {
        val aliases = plugin.aliasConfig.aliases
            .toList()
            .sortedBy { it.first }
            .filter { (alias, data) ->
                searchQuery.isBlank() ||
                    alias.contains(searchQuery, ignoreCase = true) ||
                    data.command.contains(searchQuery, ignoreCase = true) ||
                    data.description.contains(searchQuery, ignoreCase = true)
            }

        builder.dsl {
            clear("ListContainer")
            text("SelectedLabel", "Selected: ${selectedAlias?.let { "/$it" } ?: "(none)"}")
            value("SearchField", searchQuery)
        }

        eventBuilder.dsl {
            onClick("AddButton", "Add")
            onClick("RemoveButton", "Remove")
            onValueChanged("SearchField", "Search", captureValue = true)
        }

        aliases.forEachIndexed { index, (alias, data) ->
            builder.dsl {
                appendTo("ListContainer", ROW_UI_PATH)
                set("#ListContainer[$index] #SelectLabel.Text", alias)
                set("#ListContainer[$index] #CommandText.Text", data.command)
                set("#ListContainer[$index] #DescText.Text", data.description)
            }

            eventBuilder.addEventBinding(
                com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType.Activating,
                "#ListContainer[$index] #SelectButton",
                EventData().append("Action", "Select").append("Alias", alias),
                false
            )
            eventBuilder.addEventBinding(
                com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType.Activating,
                "#ListContainer[$index] #EditButton",
                EventData().append("Action", "Edit").append("Alias", alias),
                false
            )
        }
    }

    companion object {
        private const val UI_PATH = "aliases.ui"
        private const val ROW_UI_PATH = "alias_row.ui"
    }
}
