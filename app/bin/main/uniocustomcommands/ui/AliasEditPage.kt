package uniocustomcommands.ui

import com.github.ssquadteam.talelib.ui.command.dsl
import com.github.ssquadteam.talelib.ui.event.parseEventData
import com.github.ssquadteam.talelib.ui.event.dsl
import com.hypixel.hytale.component.Ref
import com.hypixel.hytale.component.Store
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore
import uniocustomcommands.AliasData
import uniocustomcommands.UnioCustomCommands

class AliasEditPage(
    private val plugin: UnioCustomCommands,
    private val playerRef: PlayerRef,
    private val originalAlias: String?
) : CustomUIPage(playerRef, CustomPageLifetime.CanDismiss) {

    private var aliasValue: String = originalAlias.orEmpty()
    private var commandValue: String = ""
    private var descriptionValue: String = ""

    override fun build(
        ref: Ref<EntityStore>,
        builder: UICommandBuilder,
        eventBuilder: UIEventBuilder,
        store: Store<EntityStore>
    ) {
        val data = originalAlias?.let { plugin.aliasConfig.aliases[it] }
        if (data != null) {
            commandValue = data.command
            descriptionValue = data.description
        }

        builder.append(UI_PATH)
        builder.dsl {
            text("TitleLabel", if (originalAlias == null) "Add Alias" else "Edit Alias")
            value("AliasField", aliasValue)
            value("CommandField", commandValue)
            value("DescriptionField", descriptionValue)
        }

        eventBuilder.dsl {
            onClickButton("SaveButton")
            onClickButton("CancelButton")
            onValueChanged("AliasField", "AliasChanged", captureValue = true)
            onValueChanged("CommandField", "CommandChanged", captureValue = true)
            onValueChanged("DescriptionField", "DescriptionChanged", captureValue = true)
        }
    }

    override fun handleDataEvent(ref: Ref<EntityStore>, store: Store<EntityStore>, rawData: String) {
        val event = parseEventData(rawData)
        when (event.action) {
            "AliasChanged" -> aliasValue = event.value?.trim().orEmpty()
            "CommandChanged" -> commandValue = event.value?.trim().orEmpty()
            "DescriptionChanged" -> descriptionValue = event.value?.trim().orEmpty()
            "SaveButton" -> {
                val alias = aliasValue.lowercase().trim()
                if (alias.isBlank()) {
                    plugin.sendPlayerMessage(playerRef, "Alias cannot be empty.")
                    return
                }
                if (commandValue.isBlank()) {
                    plugin.sendPlayerMessage(playerRef, "Command cannot be empty.")
                    return
                }
                plugin.upsertAlias(alias, commandValue, descriptionValue)
                plugin.sendPlayerMessage(playerRef, "Saved /$alias -> /$commandValue")
                plugin.openAliasList(playerRef)
            }
            "CancelButton" -> plugin.openAliasList(playerRef)
        }
    }

    companion object {
        private const val UI_PATH = "alias_edit.ui"
    }
}
