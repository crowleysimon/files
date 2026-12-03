package com.crowleysimon.files.testing

import com.crowleysimon.files.data.StorageLocations
import com.crowleysimon.files.domain.StorageRoot
import com.crowleysimon.files.domain.StorageShortcut
import com.crowleysimon.files.domain.StorageUsage

class FakeStorageLocations(
    var roots: List<StorageRoot> = emptyList(),
    var usage: Map<String, StorageUsage> = emptyMap(),
) : StorageLocations {
    override fun roots(): List<StorageRoot> = roots

    override fun shortcuts(root: StorageRoot): List<StorageShortcut> =
        com.crowleysimon.files.data.StorageShortcuts.existing(root.path)

    override fun usage(root: StorageRoot): StorageUsage? = usage[root.path]
}
