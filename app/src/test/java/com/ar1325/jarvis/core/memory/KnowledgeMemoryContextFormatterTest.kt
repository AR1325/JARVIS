package com.ar1325.jarvis.core.memory

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeMemoryContextFormatterTest {
    @Test
    fun returnsNullWhenThereAreNoKnowledgeBranches() {
        assertNull(KnowledgeMemoryContextFormatter.format(KnowledgeGraphSnapshot.empty()))
    }

    @Test
    fun includesRecentMemoriesAndConnectedTopicsWithoutRawEvidence() {
        val graph = KnowledgeGraphMerger.merge(
            KnowledgeGraphSnapshot.empty(1L),
            listOf(
                KnowledgeCandidate(
                    label = "JARVIS",
                    kind = KnowledgeKind.PROJECT,
                    description = "Asistente local para Android.",
                    evidence = "Estoy desarrollando JARVIS.",
                    confidence = 0.9,
                    tags = listOf("Android", "IA local")
                )
            ),
            now = 2L
        )

        val context = KnowledgeMemoryContextFormatter.format(graph)

        assertTrue(context!!.contains("[PROJECT] JARVIS"))
        assertTrue(context.contains("Android"))
        assertTrue(context.contains("REFERENCIAS DE MEMORIA"))
        assertFalse(context.contains("Estoy desarrollando JARVIS"))
        assertTrue(context.length <= 1_500)
    }

    @Test
    fun selectsOnlyMemoriesRelevantToTheCurrentQuestion() {
        val graph = KnowledgeGraphMerger.merge(
            KnowledgeGraphSnapshot.empty(1L),
            listOf(
                KnowledgeCandidate(
                    label = "JARVIS",
                    kind = KnowledgeKind.PROJECT,
                    description = "Asistente local para Android.",
                    evidence = "Estoy desarrollando JARVIS.",
                    confidence = 0.9,
                    tags = listOf("Android")
                ),
                KnowledgeCandidate(
                    label = "Minecraft",
                    kind = KnowledgeKind.INTEREST,
                    description = "Proyecto de servidor de Minecraft.",
                    evidence = "Estoy preparando un servidor de Minecraft.",
                    confidence = 0.9,
                    tags = listOf("Minecraft")
                )
            ),
            now = 2L
        )

        val jarvisContext = KnowledgeMemoryContextFormatter.format(
            graph, query = "¿Cómo sigo con JARVIS?"
        )
        val unrelatedContext = KnowledgeMemoryContextFormatter.format(
            graph, query = "¿Qué puedo cocinar hoy?"
        )

        assertTrue(jarvisContext!!.contains("JARVIS"))
        assertFalse(jarvisContext.contains("Minecraft"))
        assertNull(unrelatedContext)
    }

    @Test
    fun limitsTheNumberOfMemoriesAndSupportsShortContextBudgets() {
        val candidates = (1..5).map { index ->
            KnowledgeCandidate(
                label = "Proyecto $index",
                kind = KnowledgeKind.PROJECT,
                description = "Descripción del proyecto $index.",
                evidence = "Estoy desarrollando el proyecto número $index.",
                confidence = 0.8
            )
        }
        var graph = KnowledgeGraphSnapshot.empty(1L)
        candidates.forEachIndexed { index, candidate ->
            graph = KnowledgeGraphMerger.merge(
                graph, listOf(candidate), now = index.toLong() + 2L
            )
        }

        val context = KnowledgeMemoryContextFormatter.format(
            graph,
            maxMemories = 2,
            maxCharacters = 400
        )

        assertTrue(context!!.contains("Proyecto 5"))
        assertTrue(context.contains("Proyecto 4"))
        assertFalse(context.contains("Proyecto 3"))
        assertTrue(context.length <= 400)
    }
}
