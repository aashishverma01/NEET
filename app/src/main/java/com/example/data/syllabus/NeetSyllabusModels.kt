package com.example.data.syllabus

enum class SyllabusStatus(val key: String, val label: String, val indicator: String) {
    UNEXPOSED("UNEXPOSED", "Unexposed", "🔴"),
    EXPOSED("EXPOSED", "Exposed", "🟡"),
    MASTERED("MASTERED", "Mastered", "🟢");

    fun next(): SyllabusStatus = when (this) {
        UNEXPOSED -> EXPOSED
        EXPOSED -> MASTERED
        MASTERED -> UNEXPOSED
    }

    companion object {
        fun fromKey(raw: String): SyllabusStatus =
            entries.firstOrNull { it.key == raw } ?: UNEXPOSED
    }
}

enum class SyllabusSubject(val key: String, val displayName: String) {
    PHYSICS("PHYSICS", "Physics"),
    CHEMISTRY("CHEMISTRY", "Chemistry"),
    BOTANY("BOTANY", "Botany"),
    ZOOLOGY("ZOOLOGY", "Zoology");

    companion object {
        fun fromKey(raw: String): SyllabusSubject =
            entries.firstOrNull { it.key == raw } ?: PHYSICS
    }
}

enum class ChemistryBranch(val key: String, val displayName: String) {
    NONE("NONE", "General"),
    PHYSICAL("PHYSICAL", "Physical"),
    INORGANIC("INORGANIC", "Inorganic"),
    ORGANIC("ORGANIC", "Organic");

    companion object {
        fun fromKey(raw: String): ChemistryBranch =
            entries.firstOrNull { it.key == raw } ?: NONE
    }
}

data class SyllabusTopic(
    val topicId: String,
    val title: String,
    val subtopics: List<String>
)

data class OfficialSyllabusChapter(
    val chapterId: String,
    val classLevel: Int,
    val subject: SyllabusSubject,
    val chemistryBranch: ChemistryBranch = ChemistryBranch.NONE,
    val officialUnit: String,
    val chapterName: String,
    val topics: List<SyllabusTopic>
) {
    val totalTopicCount: Int get() = topics.size
    val totalSubtopicCount: Int get() = topics.sumOf { it.subtopics.size }
}

data class SyllabusStats(
    val chapterCount: Int,
    val topicCount: Int,
    val subtopicCount: Int,
    val class11Chapters: Int,
    val class12Chapters: Int
)

object NeetOfficialSyllabus {
    val allChapters: List<OfficialSyllabusChapter> by lazy {
        NeetPhysicsSyllabus.chapters +
            NeetChemistrySyllabus.chapters +
            NeetBiologySyllabus.chapters
    }

    val chaptersById: Map<String, OfficialSyllabusChapter> by lazy {
        allChapters.associateBy { it.chapterId }
    }

    fun stats(): SyllabusStats = SyllabusStats(
        chapterCount = allChapters.size,
        topicCount = allChapters.sumOf { it.totalTopicCount },
        subtopicCount = allChapters.sumOf { it.totalSubtopicCount },
        class11Chapters = allChapters.count { it.classLevel == 11 },
        class12Chapters = allChapters.count { it.classLevel == 12 }
    )
}
