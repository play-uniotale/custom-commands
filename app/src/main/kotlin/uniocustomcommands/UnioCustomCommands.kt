package uniocustomcommands

import com.github.ssquadteam.talelib.TalePlugin
import com.github.ssquadteam.talelib.config.config
import com.github.ssquadteam.talelib.inventory.getPlayerComponent
import com.github.ssquadteam.talelib.message.toMessage
import com.hypixel.hytale.server.core.plugin.JavaPluginInit
import com.hypixel.hytale.server.core.universe.PlayerRef
import com.hypixel.hytale.server.core.universe.Universe
import uniocustomcommands.ui.AliasEditPage
import uniocustomcommands.ui.AliasListPage
import uniocustomcommands.ui.CommandsPage

class UnioCustomCommands(init: JavaPluginInit) : TalePlugin(init) {

    private val configManager = config(AliasConfig())
    val aliasConfig: AliasConfig get() = configManager.config
    private val registeredAliases = mutableSetOf<String>()

    override fun onStart() {
        info("UnioCustomCommands starting...")
        
        // Initial load and registration
        reloadAndRegister()
        
        // Register main command
        taleCommands.register(UnioCommand(this))
        // Register commands list UI
        taleCommands.register(CommandsCommand(this))
        
        info("UnioCustomCommands enabled! Use /ucc reload to refresh configs.")
    }

    internal fun reloadAndRegister() {
        // Reload config from disk
        configManager.reload()
        
        val aliases = aliasConfig.aliases

        // Register by base command (first token), so multi-word aliases work
        val activeBases = mutableSetOf<String>()
        aliases.keys.forEach { alias ->
            val base = alias.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty()
            if (base.isBlank()) return@forEach
            activeBases.add(base)
            if (!registeredAliases.contains(base)) {
                info("Registering NEW alias base: /$base")
                taleCommands.register(AliasCommand(base, "Alias base for /$base", this))
                registeredAliases.add(base)
            }
        }

        // Unregister bases that no longer exist in config
        val toRemove = registeredAliases.filter { it !in activeBases }
        if (toRemove.isNotEmpty()) {
            val registry = com.hypixel.hytale.server.core.command.system.CommandManager.get().commandRegistration
            toRemove.forEach { base ->
                (registry as? MutableMap<String, *>)?.remove(base)
                registeredAliases.remove(base)
                info("Unregistered alias base: /$base")
            }
        }
    }

    fun upsertAlias(alias: String, command: String, description: String) {
        val key = alias.lowercase()
        configManager.update {
            val updated = aliases.toMutableMap()
            updated[key] = AliasData(command, description)
            copy(aliases = updated)
        }
        reloadAndRegister()
    }

    fun removeAlias(alias: String): Boolean {
        val key = alias.lowercase()
        val updated = aliasConfig.aliases.toMutableMap()
        val removed = updated.remove(key) != null
        if (removed) {
            configManager.update { copy(aliases = updated) }
        }
        return removed
    }

    fun openAliasList(playerRef: PlayerRef, searchQuery: String = "", selectedAlias: String? = null) {
        runOnPlayerWorld(playerRef) {
            val player = playerRef.getPlayerComponent() ?: return@runOnPlayerWorld
            val ref = playerRef.reference ?: return@runOnPlayerWorld
            player.pageManager.openCustomPage(ref, ref.store, AliasListPage(this, playerRef, searchQuery, selectedAlias))
        }
    }

    fun openAliasEdit(playerRef: PlayerRef, alias: String?) {
        runOnPlayerWorld(playerRef) {
            val player = playerRef.getPlayerComponent() ?: return@runOnPlayerWorld
            val ref = playerRef.reference ?: return@runOnPlayerWorld
            player.pageManager.openCustomPage(ref, ref.store, AliasEditPage(this, playerRef, alias))
        }
    }

    fun openCommandsPage(playerRef: PlayerRef, selectedCategory: String? = null) {
        runOnPlayerWorld(playerRef) {
            val player = playerRef.getPlayerComponent() ?: return@runOnPlayerWorld
            val ref = playerRef.reference ?: return@runOnPlayerWorld
            player.pageManager.openCustomPage(ref, ref.store, CommandsPage(this, playerRef, selectedCategory))
        }
    }

    fun sendPlayerMessage(playerRef: PlayerRef, message: String) {
        playerRef.sendMessage(message.toMessage())
    }

    private fun runOnPlayerWorld(playerRef: PlayerRef, block: () -> Unit) {
        val worldUuid = playerRef.worldUuid
        val world = if (worldUuid != null) Universe.get().getWorld(worldUuid) else Universe.get().defaultWorld
        if (world == null) {
            block()
            return
        }
        world.execute(block)
    }

    override fun onShutdown() {
        info("UnioCustomCommands disabled!")
    }
}
