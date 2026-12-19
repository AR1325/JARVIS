package com.ar1325.jarvis.core.memory

import org.json.JSONObject

object KnowledgeCandidateExtractor {
    private val patterns = listOf(
        Regex("""(?iu)\b(?:estoy|ando)\s+(?:desarrollando|construyendo|creando|trabajando en)\s+(.{4,100})""") to KnowledgeKind.PROJECT,
        Regex("""(?iu)\bme interesa(?:n)?\s+(.{3,100})""") to KnowledgeKind.INTEREST,
        Regex("""(?iu)\bme gusta(?:n)?\s+(.{3,100})""") to KnowledgeKind.INTEREST,
        Regex("""(?iu)\bmi objetivo es\s+(.{4,100})""") to KnowledgeKind.GOAL,
        Regex("""(?iu)\bquiero\s+(?:aprender|desarrollar|crear|construir|estudiar|trabajar|mejorar|convertirme|ser|dedicarme|lanzar|diseñar|implementar|programar|montar)\s+(.{3,100})""") to KnowledgeKind.GOAL,
        Regex("""(?iu)\bme gustar[ií]a\s+(.{4,100})""") to KnowledgeKind.GOAL,
        Regex("""(?iu)\bprefiero\s+(.{3,100})""") to KnowledgeKind.PREFERENCE,
        Regex("""(?iu)\bestudio\s+(.{3,100})""") to KnowledgeKind.FACT,
        Regex("""(?iu)\bsoy estudiante de\s+(.{3,100})""") to KnowledgeKind.FACT
    )

    fun fromExplicitText(text: String): List<KnowledgeCandidate> {
        val cleaned = text.trim()
        if (cleaned.isBlank() || cleaned.length > 700) return emptyList()
        val normalized = cleaned.lowercase()
        if (normalized.endsWith("?") || normalized.startsWith("¿") ||
            normalized.startsWith("imagina ") || normalized.startsWith("supongamos ") ||
            Regex("""(?iu)\bquiero\s+(saber|conocer|entender|preguntar)\b""").containsMatchIn(cleaned)
        ) return emptyList()

        if (containsSensitiveMaterial(cleaned)) return emptyList()

        return patterns.mapNotNull { (pattern, kind) ->
            val match = pattern.find(cleaned) ?: return@mapNotNull null
            val subject = match.groupValues.getOrNull(1)
                ?.trim()
                ?.trimEnd('.', '!', '?', ';', ':')
                ?.take(72)
                .orEmpty()
            if (subject.length < 3 || subject.split(' ').size > 13) return@mapNotNull null
            KnowledgeCandidate(
                label = subject.replaceFirstChar { it.uppercase() },
                kind = kind,
                description = match.value.trim().take(220),
                evidence = match.value.trim().take(320),
                confidence = 0.72,
                tags = topicTags(cleaned)
            )
        }.distinctBy { KnowledgeGraphMerger.normalize(it.label) + it.kind.name }
    }

    fun mayContainExplicitMemorySignal(text: String): Boolean {
        val cleaned = text.trim()
        if (cleaned.length !in 6..700 || cleaned.startsWith("¿") || cleaned.endsWith("?")) {
            return false
        }
        if (containsSensitiveMaterial(cleaned)) return false
        return Regex(
            """(?iu)\b(yo|me|mi|mis|soy|estoy|ando|quiero|prefiero|tengo|estudio|trabajo|vivo|mi objetivo|mi proyecto|me interesa|me gusta)\b"""
        ).containsMatchIn(cleaned)
    }

    fun parseModelOutput(raw: String, sourceText: String): List<KnowledgeCandidate> {
        if (containsSensitiveMaterial(sourceText)) return emptyList()
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()

        return runCatching {
            val root = JSONObject(raw.substring(start, end + 1))
            val memories = root.optJSONArray("memories") ?: return@runCatching emptyList()
            buildList {
                for (index in 0 until minOf(memories.length(), 8)) {
                    val item = memories.optJSONObject(index) ?: continue
                    val label = item.optString("label").trim().take(72)
                    val type = runCatching {
                        KnowledgeKind.valueOf(item.optString("type").uppercase())
                    }.getOrNull() ?: continue
                    val evidence = item.optString("evidence").trim().take(320)
                    val confidence = item.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
                    if (label.length < 3 || evidence.length < 8 ||
                        confidence < 0.60 ||
                        !isSupportedBySource(evidence, sourceText) ||
                        !isLabelSupportedByEvidence(label, evidence)
                    ) continue
                    val tagsJson = item.optJSONArray("tags")
                    val normalizedSource = KnowledgeGraphMerger.normalize(sourceText)
                    val tags = if (tagsJson == null) emptyList() else buildList {
                        for (tagIndex in 0 until minOf(tagsJson.length(), 4)) {
                            val tag = tagsJson.optString(tagIndex).trim().take(48)
                            if (tag.isNotBlank() &&
                                normalizedSource.contains(KnowledgeGraphMerger.normalize(tag))
                            ) add(tag)
                        }
                    }
                    add(
                        KnowledgeCandidate(
                            label = label,
                            kind = type,
                            description = evidence,
                            evidence = evidence,
                            confidence = confidence,
                            tags = tags
                        )
                    )
                }
            }.distinctBy { KnowledgeGraphMerger.normalize(it.label) + it.kind.name }
        }.getOrDefault(emptyList())
    }

    private fun containsSensitiveMaterial(text: String): Boolean {
        val sensitiveTerms = listOf(
            "salud", "enfermedad", "diagnostico", "medico", "medicina",
            "medicamento", "tratamiento", "pastillas", "ansiedad", "depresion", "terapia",
            "religion", "politica", "partido politico", "afiliacion politica",
            "sindicato", "sexual", "orientacion", "antecedentes",
            "raza", "etnia", "nacionalidad", "origen nacional", "panameño", "panameña",
            "contraseña", "password", "clave privada", "token secreto", "access token", "api key", "cuenta bancaria"
        )
        val normalizedText = KnowledgeGraphMerger.normalize(text)
        return sensitiveTerms.any { KnowledgeGraphMerger.normalize(it) in normalizedText }
    }

    private fun isLabelSupportedByEvidence(label: String, evidence: String): Boolean {
        val labelTokens = KnowledgeGraphMerger.normalize(label)
            .split(' ')
            .filter { it.length > 2 }
        val evidenceTokens = KnowledgeGraphMerger.normalize(evidence)
            .split(' ')
            .toSet()
        return labelTokens.isNotEmpty() && labelTokens.all { it in evidenceTokens }
    }

    private fun isSupportedBySource(evidence: String, source: String): Boolean {
        val normalizedEvidence = KnowledgeGraphMerger.normalize(evidence)
        val normalizedSource = KnowledgeGraphMerger.normalize(source)
        return normalizedEvidence.length >= 8 &&
            normalizedSource.contains(normalizedEvidence)
    }

    private fun topicTags(text: String): List<String> {
        val topics = listOf(
            "Android", "inteligencia artificial", "IA local", "programación",
            "educación", "Linux", "Minecraft", "música", "videojuegos"
        )
        val normalized = KnowledgeGraphMerger.normalize(text)
        return topics.filter { KnowledgeGraphMerger.normalize(it) in normalized }
            .take(4)
    }
}
