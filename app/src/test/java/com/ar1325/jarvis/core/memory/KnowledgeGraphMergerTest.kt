package com.ar1325.jarvis.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeGraphMergerTest {
    @Test
    fun mergeCreatesPersonalBranchAndKeepsEvidence() {
        val initial = KnowledgeGraphSnapshot.empty(now = 1L)
        val candidate = KnowledgeCandidate(
            label = "JARVIS",
            kind = KnowledgeKind.PROJECT,
            description = "Desarrolla un asistente local.",
            evidence = "Estoy desarrollando JARVIS.",
            confidence = 0.91,
            tags = listOf("Android", "IA local")
        )

        val result = KnowledgeGraphMerger.merge(initial, listOf(candidate), now = 2L)

        val root = result.nodes.single { it.id == KnowledgeGraphSnapshot.ROOT_ID }
        val project = result.nodes.single { it.label == "JARVIS" }
        assertEquals(KnowledgeKind.PERSON, root.kind)
        assertEquals(KnowledgeKind.PROJECT, project.kind)
        assertEquals("DEVELOPS", result.edges.single {
            it.sourceId == root.id && it.targetId == project.id
        }.relation)
        assertEquals(2, result.nodes.count { it.kind == KnowledgeKind.TOPIC })
        assertEquals("Estoy desarrollando JARVIS.", project.evidence.single().excerpt)
    }

    @Test
    fun repeatedKnowledgeUpdatesExistingNodeInsteadOfDuplicatingIt() {
        val candidate = KnowledgeCandidate(
            label = "JARVIS",
            kind = KnowledgeKind.PROJECT,
            description = "Asistente local para Android.",
            evidence = "Estoy desarrollando JARVIS.",
            confidence = 0.75
        )
        val first = KnowledgeGraphMerger.merge(
            KnowledgeGraphSnapshot.empty(1L), listOf(candidate), now = 2L
        )
        val second = KnowledgeGraphMerger.merge(
            first, listOf(candidate.copy(evidence = "Sigo trabajando en JARVIS.")), now = 3L
        )

        val projects = second.nodes.filter { it.kind == KnowledgeKind.PROJECT }
        assertEquals(1, projects.size)
        assertEquals(2, projects.single().occurrenceCount)
        assertEquals(2, projects.single().evidence.size)
    }

    @Test
    fun deleteRemovesConnectedEdgesButNeverTheAbrahamRoot() {
        val graph = KnowledgeGraphMerger.merge(
            KnowledgeGraphSnapshot.empty(),
            listOf(
                KnowledgeCandidate(
                    label = "JARVIS",
                    kind = KnowledgeKind.PROJECT,
                    description = "Proyecto.",
                    evidence = "Estoy desarrollando JARVIS.",
                    confidence = 0.9,
                    tags = listOf("Android")
                )
            )
        )
        val project = graph.nodes.single { it.kind == KnowledgeKind.PROJECT }
        val result = KnowledgeGraphMerger.deleteNode(graph, project.id)

        assertTrue(result.nodes.none { it.id == project.id })
        assertFalse(result.edges.any { it.sourceId == project.id || it.targetId == project.id })
        assertTrue(result.nodes.any { it.id == KnowledgeGraphSnapshot.ROOT_ID })
        assertTrue(result.nodes.none { it.kind == KnowledgeKind.TOPIC })
        assertEquals(graph, KnowledgeGraphMerger.deleteNode(graph, KnowledgeGraphSnapshot.ROOT_ID))
    }

    @Test
    fun modelExtractionRejectsEvidenceThatIsNotLiteralSourceText() {
        val source = "Estoy desarrollando una aplicación de inteligencia artificial local para Android."
        val modelOutput = """
            {"memories":[
              {
                "label":"Aplicación local",
                "type":"PROJECT",
                "description":"Desarrollo de software.",
                "evidence":"Estoy desarrollando una aplicación de inteligencia artificial local para Windows.",
                "confidence":0.99,
                "tags":["Android"]
              }
            ]}
        """.trimIndent()

        assertTrue(
            KnowledgeCandidateExtractor.parseModelOutput(modelOutput, source).isEmpty()
        )
    }

    @Test
    fun modelExtractionRejectsUnsupportedLabelsAndFiltersInventedTags() {
        val source = "Estoy desarrollando JARVIS para Android."
        val unsupportedLabel = """
            {"memories":[
              {
                "label":"Ingeniería aeroespacial",
                "type":"PROJECT",
                "description":"Proyecto de software.",
                "evidence":"Estoy desarrollando JARVIS para Android.",
                "confidence":0.99,
                "tags":["Android"]
              }
            ]}
        """.trimIndent()
        val groundedLabel = """
            {"memories":[
              {
                "label":"JARVIS",
                "type":"PROJECT",
                "description":"Proyecto de software.",
                "evidence":"Estoy desarrollando JARVIS para Android.",
                "confidence":0.99,
                "tags":["Android","NASA"]
              }
            ]}
        """.trimIndent()

        assertTrue(
            KnowledgeCandidateExtractor.parseModelOutput(unsupportedLabel, source).isEmpty()
        )
        val accepted = KnowledgeCandidateExtractor.parseModelOutput(groundedLabel, source).single()
        assertEquals("Estoy desarrollando JARVIS para Android.", accepted.description)
        assertEquals(listOf("Android"), accepted.tags)
    }

    @Test
    fun memorySignalGateIgnoresOrdinaryQuestions() {
        assertTrue(
            KnowledgeCandidateExtractor.mayContainExplicitMemorySignal(
                "Estoy desarrollando un asistente local."
            )
        )
        assertFalse(
            KnowledgeCandidateExtractor.mayContainExplicitMemorySignal(
                "¿Cómo funciona un asistente local?"
            )
        )
    }

    @Test
    fun disabledMemoryDoesNotCollectNewKnowledge() {
        val disabled = KnowledgeGraphSnapshot.empty().copy(memoryEnabled = false)
        val candidate = KnowledgeCandidate(
            label = "Linux",
            kind = KnowledgeKind.INTEREST,
            description = "Le interesa Linux.",
            evidence = "Me interesa Linux.",
            confidence = 0.9
        )

        val result = KnowledgeGraphMerger.merge(disabled, listOf(candidate))
        assertEquals(disabled, result)
    }

    @Test
    fun heuristicExtractorOnlyKeepsExplicitStatements() {
        val project = KnowledgeCandidateExtractor.fromExplicitText(
            "Estoy desarrollando un asistente local llamado JARVIS."
        )
        val interest = KnowledgeCandidateExtractor.fromExplicitText("Me interesa la inteligencia artificial.")
        val question = KnowledgeCandidateExtractor.fromExplicitText("¿Qué es la inteligencia artificial?")
        val durableGoal = KnowledgeCandidateExtractor.fromExplicitText("Quiero aprender Python.")
        val transientCommand = KnowledgeCandidateExtractor.fromExplicitText("Quiero bajar el volumen, por favor.")

        assertTrue(project.any { it.kind == KnowledgeKind.PROJECT })
        assertTrue(durableGoal.any { it.kind == KnowledgeKind.GOAL })
        assertTrue(transientCommand.isEmpty())
        val goal = KnowledgeCandidateExtractor.fromExplicitText(
            "Me gustaría implementar un mapa de conocimiento."
        )
        val indirectQuestion = KnowledgeCandidateExtractor.fromExplicitText(
            "Quiero saber cómo funciona la inteligencia artificial"
        )
        val sensitive = KnowledgeCandidateExtractor.fromExplicitText(
            "Estoy desarrollando una herramienta para registrar un diagnóstico médico."
        )

        assertTrue(interest.any { it.kind == KnowledgeKind.INTEREST })
        assertTrue(goal.any { it.kind == KnowledgeKind.GOAL })
        assertTrue(indirectQuestion.isEmpty())
        assertTrue(sensitive.isEmpty())
        assertTrue(question.isEmpty())
    }
}
