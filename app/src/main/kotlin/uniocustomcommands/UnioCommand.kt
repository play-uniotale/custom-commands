package uniocustomcommands

import com.github.ssquadteam.talelib.command.TaleCommand
import com.github.ssquadteam.talelib.command.TaleContext

class UnioCommand(private val plugin: UnioCustomCommands) : TaleCommand("ucc", "Global plugin command") {

    // Optional named arg still supported (e.g., --action=reload)
    private val actionArg = optionalString("action", "Action to perform")

    init {
        // Allow /ucc reload without --action flag
        setAllowsExtraArguments(true)
        // Short permission node for this command
        requirePermission("unio.ucc.ucc")
    }

    override fun onExecute(ctx: TaleContext) {
        val fromFlag = (ctx.get(actionArg) ?: "").lowercase()
        val action = if (fromFlag.isNotBlank()) {
            fromFlag
        } else {
            val rawInput = ctx.raw.getInputString().trim()
            val tokens = tokenize(rawInput)
            val first = tokens.firstOrNull()?.removePrefix("/")
            if (first != null && first.equals("ucc", ignoreCase = true)) {
                tokens.drop(1).firstOrNull()?.lowercase().orEmpty()
            } else {
                tokens.firstOrNull()?.lowercase().orEmpty()
            }
        }
        // Debugging log
        plugin.info("Debug: /ucc command executed. Action arg: '$action'")
        
        if (action == "reload") {
            try {
                plugin.reloadAndRegister()
                ctx.reply("Configuration and commands reloaded successfully!")
            } catch (e: Exception) {
                plugin.info("[ERROR] Failed to reload configuration: ${e.message}")
                e.printStackTrace()
                ctx.reply("Failed to reload! Check console for errors. Details: ${e.message}")
            }
        } else if (action == "ui" || action == "menu") {
            val player = ctx.requirePlayer("This command can only be used in-game.")
            if (player == null) return
            val playerRef = player.playerRef
            plugin.openAliasList(playerRef)
            ctx.reply("Alias manager opened.")
        } else {
            ctx.reply("UnioCustomCommands - Usage: /ucc reload | /ucc ui")
        }
    }

    private fun tokenize(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '"' -> inQuotes = !inQuotes
                c.isWhitespace() && !inQuotes -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.setLength(0)
                    }
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }
}
