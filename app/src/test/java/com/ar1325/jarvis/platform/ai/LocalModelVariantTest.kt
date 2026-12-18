package com.ar1325.jarvis.platform.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalModelVariantTest {
    @Test
    fun gemmaIsTheDefaultModelAndUsesTheAndroidLitertBundle() {
        val model = LocalModelVariant.GEMMA_4_E2B
        assertEquals("gemma-4-e2b-it", model.id)
        assertEquals("gemma-4-E2B-it.litertlm", model.fileName)
        assertTrue(model.downloadUrl.contains("litert-community/gemma-4-E2B-it-litert-lm"))
        assertEquals(64, model.expectedSha256?.length)
        assertTrue(model.minimumFileSize >= 2_400_000_000L)
    }

    @Test
    fun qwenRetainsThePreviouslyDownloadedFilenameAndPinnedRevision() {
        val model = LocalModelVariant.QWEN3_06B
        assertEquals(
            "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
            model.fileName
        )
        assertTrue(model.downloadUrl.contains("e6bb3e4a1eb3f663153f0c1c12b735d64be657a7"))
        assertEquals(300L * 1024L * 1024L, model.minimumFileSize)
    }

    @Test
    fun modelIdsResolveWithoutSilentlyAcceptingUnknownValues() {
        assertEquals(
            LocalModelVariant.GEMMA_4_E2B,
            LocalModelVariant.fromId("gemma-4-e2b-it")
        )
        assertEquals(
            LocalModelVariant.QWEN3_06B,
            LocalModelVariant.fromId("qwen3-0.6b")
        )
        assertNull(LocalModelVariant.fromId("unknown-model"))
        assertNull(LocalModelVariant.fromId(null))
    }
}
