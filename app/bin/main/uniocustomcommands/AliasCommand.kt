package uniocustomcommands

import com.github.ssquadteam.talelib.command.TaleCommand
import com.github.ssquadteam.talelib.command.TaleContext
import com.hypixel.hytale.server.core.command.system.CommandManager

/**
 * A command that redirects execution to another command, supporting parameters and dynamic config.
 * @param name The alias command name (e.g., "pay")
 * @param plugin Reference to the main plugin for config access
 */
class AliasCommand(
    name: String,
    description: String,
    private val plugin: UnioCustomCommands
) : TaleCommand(name, description) {

    init {
        // Allow extra positional arguments without strict parsing
        setAllowsExtraArguments(true)
        // Short permission node for this alias command
        requirePermission("unio.ucc.alias")
    }

    override fun onExecute(ctx: TaleContext) {
        val sender = ctx.sender

        // Parse raw input to allow /pay Nick 50 (without --arg syntax)
        val rawInput = ctx.raw.getInputString().trim()
        val tokens = tokenize(rawInput)
        val first = tokens.firstOrNull()?.removePrefix("/")
        if (first == null || !first.equals(name, ignoreCase = true)) {
            ctx.reply("Invalid alias invocation.")
            return
        }

        // Resolve best matching alias (supports multi-word aliases like "help home")
        val resolved = resolveAlias(tokens)
        if (resolved == null) {
            ctx.reply("This alias is no longer active in the configuration.")
            return
        }

        val (aliasKey, aliasData) = resolved
        val aliasTokens = aliasKey.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val args = if (tokens.size > aliasTokens.size) tokens.drop(aliasTokens.size) else emptyList()

        // Combine target command with arguments
        // Example: target "money pay", args "TestUser 100" -> "money pay TestUser 100"
        val argsString = if (args.isNotEmpty()) args.joinToString(" ") else ""
        val finalCommand = if (argsString.isNotEmpty()) "${aliasData.command} $argsString" else aliasData.command

        if (isSelfLoop(aliasKey, finalCommand)) {
            ctx.reply("Alias /$aliasKey points to itself. Aborting to avoid a loop.")
            return
        }
        
        // Execute
        CommandManager.get().handleCommand(sender, finalCommand)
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
                c == '"' -> {
                    inQuotes = !inQuotes
                }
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

    private fun resolveAlias(tokens: List<String>): Pair<String, AliasData>? {
        if (tokens.isEmpty()) return null
        val base = tokens.first().removePrefix("/").lowercase()
        val candidates = plugin.aliasConfig.aliases
            .keys
            .filter { key ->
                val keyTokens = key.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                keyTokens.isNotEmpty() && keyTokens.first().equals(base, ignoreCase = true)
            }
            .sortedByDescending { it.trim().split(Regex("\\s+")).size }

        for (key in candidates) {
            val keyTokens = key.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.size < keyTokens.size) continue
            var match = true
            for (i in keyTokens.indices) {
                if (!tokens[i].equals(keyTokens[i], ignoreCase = true)) {
                    match = false
                    break
                }
            }
            if (match) {
                val data = plugin.aliasConfig.aliases[key] ?: return null
                return key to data
            }
        }

        // Fallback to single-word alias
        val direct = plugin.aliasConfig.aliases[base] ?: return null
        return base to direct
    }

    private fun isSelfLoop(aliasKey: String, targetCommand: String): Boolean {
        val normalizedAlias = aliasKey.trim().lowercase().replace(Regex("\\s+"), " ")
        val normalizedTarget = targetCommand.trim()
            .removePrefix("/")
            .lowercase()
            .replace(Regex("\\s+"), " ")
        return normalizedTarget == normalizedAlias || normalizedTarget.startsWith("$normalizedAlias ")
    }
}
