package com.viscouspot.gitsync.planner

import java.io.File
import java.io.IOException

//////////////////////////////////////////////////////////////////////////////
// Saving a daily page
//
// Compare the current file with the copy opened by the editor. Write through
// a sibling file so a failed write leaves the existing page intact.
//////////////////////////////////////////////////////////////////////////////

object PlannerPageFile {
    fun saveIfUnchanged(page: File, original: String, draft: String): Boolean {
        if (page.readText() != original) return false
        if (draft == original) return true
        val temporary = File.createTempFile(".planner-", ".tmp", page.parentFile)
        try {
            temporary.writeText(draft)
            if (!temporary.renameTo(page)) throw IOException("Could not replace the planner page.")
        } finally {
            temporary.delete()
        }
        return true
    }
}
