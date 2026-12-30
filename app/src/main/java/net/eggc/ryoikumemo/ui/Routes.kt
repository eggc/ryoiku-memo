package net.eggc.ryoikumemo.ui

import android.net.Uri
import android.os.Bundle
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import net.eggc.ryoikumemo.data.StampType
import net.eggc.ryoikumemo.ui.feature.stamp.StampEditTarget

private const val ARG_MODE = "mode"
private const val ARG_TYPE = "type"
private const val ARG_NOTE = "note"
private const val ARG_TIMESTAMP = "timestamp"

/** 記録の編集画面の経路。アプリが終了しても復元できるように、開いた目的を引数に持たせる */
object StampEditRoute {
    const val PATTERN = "edit_stamp/{$ARG_MODE}/{$ARG_TIMESTAMP}?$ARG_TYPE={$ARG_TYPE}&$ARG_NOTE={$ARG_NOTE}"

    private enum class Mode { ADD, EDIT, COPY }

    val arguments = listOf(
        navArgument(ARG_TIMESTAMP) { type = NavType.LongType },
        navArgument(ARG_TYPE) { defaultValue = StampType.MEMO.name },
        navArgument(ARG_NOTE) { defaultValue = "" },
    )

    fun of(target: StampEditTarget): String = when (target) {
        is StampEditTarget.Add ->
            "edit_stamp/${Mode.ADD}/${target.timestamp}?$ARG_TYPE=${target.type.name}&$ARG_NOTE=${Uri.encode(target.note)}"

        is StampEditTarget.Edit -> "edit_stamp/${Mode.EDIT}/${target.timestamp}"
        is StampEditTarget.Copy -> "edit_stamp/${Mode.COPY}/${target.timestamp}"
    }

    fun targetOf(arguments: Bundle): StampEditTarget {
        val timestamp = arguments.getLong(ARG_TIMESTAMP)
        return when (Mode.valueOf(arguments.getString(ARG_MODE)!!)) {
            Mode.ADD -> StampEditTarget.Add(
                type = StampType.valueOf(arguments.getString(ARG_TYPE)!!),
                note = arguments.getString(ARG_NOTE).orEmpty(),
                timestamp = timestamp,
            )

            Mode.EDIT -> StampEditTarget.Edit(timestamp)
            Mode.COPY -> StampEditTarget.Copy(timestamp)
        }
    }
}

fun NavController.execute(command: NavigationCommand) {
    when (command) {
        NavigationCommand.Back -> if (previousBackStackEntry != null) popBackStack()
        is NavigationCommand.To -> {
            val current = currentDestination?.route
            if (command.route == current) return
            navigate(command.route) {
                launchSingleTop = true
                when {
                    // 下のタブからは、戻る操作でタイムラインに戻る
                    AppDestinations.entries.any { it.icon != null && it.route == command.route } ->
                        popUpTo(AppDestinations.TIMELINE.route)

                    // 編集画面は内容を破棄して離れるので、戻る先に残さない
                    current != null && (command.discardsCurrent || current == StampEditRoute.PATTERN) ->
                        popUpTo(current) { inclusive = true }
                }
            }
        }
    }
}
