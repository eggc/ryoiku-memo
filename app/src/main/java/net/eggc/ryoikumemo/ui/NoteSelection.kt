package net.eggc.ryoikumemo.ui

import net.eggc.ryoikumemo.data.Note

/** 前回選んだノートが今も使えればそのノートを、使えなければ null を返す */
fun findSelectableNote(lastNote: Note?, ownNotes: List<Note>, subscribedIds: List<String>): Note? {
    if (lastNote == null) return null
    return ownNotes.find { it.id == lastNote.id && it.ownerId == lastNote.ownerId }
        ?: lastNote.takeIf { it.sharedId != null && it.sharedId in subscribedIds }
}
