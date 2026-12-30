package net.eggc.ryoikumemo.ui.components

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import net.eggc.ryoikumemo.data.StampType

val StampTypeSetSaver: Saver<Set<StampType>, Any> = listSaver(
    save = { types -> types.map { it.name } },
    restore = { names -> names.map { StampType.valueOf(it) }.toSet() },
)
