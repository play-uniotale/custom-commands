package uniocustomcommands

import com.github.ssquadteam.talelib.command.TaleCommand
import com.github.ssquadteam.talelib.command.TaleContext

class CommandsCommand(
    private val plugin: UnioCustomCommands
) : TaleCommand("commands", "Open the commands list") {

    init {
        setAllowsExtraArguments(true)
        addAliases("c")
        requirePermission("unio.ucc.commands")
    }

    override fun onExecute(ctx: TaleContext) {
        val player = ctx.requirePlayer("This command can only be used in-game.")
        plugin.openCommandsPage(player?.playerRef ?: return)
    }
}
