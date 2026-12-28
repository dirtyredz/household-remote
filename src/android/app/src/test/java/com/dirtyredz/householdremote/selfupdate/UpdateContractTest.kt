package com.dirtyredz.householdremote.selfupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateContractTest {
    @Test fun updateRejectsWrongFlavorSignerDowngradeAndHost() {
        assertEquals("dirtyredz/household-remote", UpdateContract.REPO)
        val artifact =
            UpdateArtifact(
                "remote",
                "com.dirtyredz.householdremote.remote",
                2,
                "0.2.0",
                "a".repeat(64),
                123,
                "https://github.com/${UpdateContract.REPO}/releases/download/v0.2.0/household-remote.apk"
            )
        fun manifest(value: UpdateArtifact) =
            UpdateManifest(1, listOf(value, value.copy(flavor = "owner")))
        assertEquals(
            artifact,
            UpdateContract.select(manifest(artifact), "remote", artifact.packageName, 1)
        )
        assertEquals(
            artifact,
            UpdateContract.validate(artifact, "remote", artifact.packageName, 1)
        )
        assertThrows(Exception::class.java) {
            UpdateContract.validate(artifact, "owner", artifact.packageName, 1)
        }
        assertThrows(Exception::class.java) {
            UpdateContract.select(manifest(artifact), "remote", artifact.packageName, 2)
        }
        assertThrows(Exception::class.java) {
            UpdateContract.select(manifest(artifact), "remote", "wrong", 1)
        }
        assertThrows(Exception::class.java) {
            UpdateContract.select(
                manifest(artifact.copy(url = "http://evil/apk")),
                "remote",
                artifact.packageName,
                1
            )
        }
        assertThrows(Exception::class.java) {
            UpdateContract.verifyPackage(
                artifact,
                artifact.packageName,
                2,
                setOf("good"),
                setOf("bad")
            )
        }
        UpdateContract.verifyPackage(
            artifact,
            artifact.packageName,
            2,
            setOf("good"),
            setOf("good")
        )
    }
}
