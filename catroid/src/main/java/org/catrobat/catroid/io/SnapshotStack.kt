/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.catrobat.catroid.io

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * A stack of project snapshots (copies of code.xml) kept on disk, newest on top.
 * It is used for multi-step undo and redo. The snapshots live in the app cache,
 * so they are never exported or uploaded together with the project.
 */
class SnapshotStack(private val folderName: String, private val maxSnapshots: Int = MAX_SNAPSHOTS) {

    private fun stackDirectory(context: Context, projectDirectory: File): File =
        File(File(context.cacheDir, folderName), projectDirectory.name)

    private fun snapshots(context: Context, projectDirectory: File): List<File> {
        val files = stackDirectory(context, projectDirectory).listFiles { file ->
            file.isFile && file.name.startsWith(PREFIX) && file.name.endsWith(SUFFIX)
        } ?: return emptyList()
        // File names hold a zero-padded counter, so name order is age order.
        return files.sortedBy { it.name }
    }

    /** Copies [codeFile] on top of the stack. Returns false if it failed or nothing changed. */
    @Synchronized
    fun push(context: Context, projectDirectory: File, codeFile: File): Boolean {
        if (!codeFile.exists()) {
            return false
        }
        val directory = stackDirectory(context, projectDirectory)
        if (!directory.isDirectory && !directory.mkdirs()) {
            Log.e(TAG, "Cannot create ${directory.absolutePath}")
            return false
        }

        val existing = snapshots(context, projectDirectory)
        val newest = existing.lastOrNull()
        if (newest != null && hasSameContent(newest, codeFile)) {
            return false
        }

        val nextNumber = (newest?.let { numberOf(it) } ?: 0L) + 1
        val snapshot = File(directory, PREFIX + "%010d".format(nextNumber) + SUFFIX)
        return try {
            codeFile.copyTo(snapshot, overwrite = true)
            val total = existing.size + 1
            if (total > maxSnapshots) {
                existing.take(total - maxSnapshots).forEach { it.delete() }
            }
            true
        } catch (e: IOException) {
            Log.e(TAG, "Saving snapshot failed.", e)
            snapshot.delete()
            false
        }
    }

    /** The newest snapshot, or null if the stack is empty. The stack is not changed. */
    @Synchronized
    fun peek(context: Context, projectDirectory: File): File? =
        snapshots(context, projectDirectory).lastOrNull()

    /** Removes the newest snapshot. */
    @Synchronized
    fun drop(context: Context, projectDirectory: File) {
        snapshots(context, projectDirectory).lastOrNull()?.let {
            if (!it.delete()) {
                Log.w(TAG, "Could not delete ${it.absolutePath}")
            }
        }
    }

    @Synchronized
    fun size(context: Context, projectDirectory: File): Int =
        snapshots(context, projectDirectory).size

    @Synchronized
    fun clear(context: Context, projectDirectory: File) {
        stackDirectory(context, projectDirectory).deleteRecursively()
    }

    private fun numberOf(file: File): Long =
        file.name.removePrefix(PREFIX).removeSuffix(SUFFIX).toLongOrNull() ?: 0L

    private fun hasSameContent(first: File, second: File): Boolean {
        if (first.length() != second.length()) {
            return false
        }
        return try {
            first.inputStream().buffered().use { a ->
                second.inputStream().buffered().use { b ->
                    var same = true
                    while (same) {
                        val x = a.read()
                        val y = b.read()
                        if (x != y) {
                            same = false
                        } else if (x == -1) {
                            break
                        }
                    }
                    same
                }
            }
        } catch (e: IOException) {
            false
        }
    }

    companion object {
        private const val TAG = "SnapshotStack"
        private const val MAX_SNAPSHOTS = 20
        private const val PREFIX = "snapshot_"
        private const val SUFFIX = ".xml"

        @JvmField
        val UNDO = SnapshotStack("undo_history")

        @JvmField
        val REDO = SnapshotStack("redo_history")
    }
}
