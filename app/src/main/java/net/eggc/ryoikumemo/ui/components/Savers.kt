package net.eggc.ryoikumemo.ui.components

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import net.eggc.ryoikumemo.data.StampType

val StringSetSaver: Saver<Set<String>, Any> = listSaver(
    save = { it.toList() },
    restore = { it.toSet() },
)

val StampTypeSetSaver: Saver<Set<StampType>, Any> = listSaver(
    save = { types -> types.map { it.name } },
    restore = { names -> names.map { StampType.valueOf(it) }.toSet() },
)
