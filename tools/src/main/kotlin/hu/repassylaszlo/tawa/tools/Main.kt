package hu.repassylaszlo.tawa.tools

import java.io.File
import kotlin.system.exitProcess

/**
 * Run by scripts/tool.sh, in the build container:
 *   chime FOLDER                 writes the sounds of a sitting into FOLDER (see make_chime.sh)
 *   exe EXE ICO VERSION          puts the icon and the name and version in EXE (see build_windows.sh)
 */
fun main(args: Array<String>) {
    when {
        args.size == 2 && args[0] == "chime" -> writeChimes(File(args[1]))
        args.size == 4 && args[0] == "exe" -> {
            setIcon(File(args[1]), File(args[2]))
            setVersionInfo(File(args[1]), args[3])
        }
        else -> {
            System.err.println("Usage: chime FOLDER | exe EXE ICO VERSION")
            exitProcess(2)
        }
    }
}
