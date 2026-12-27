package com.example

import com.example.data.syllabus.ChemistryBranch
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.SyllabusSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeetSyllabusIntegrityTest {

    @Test
    fun officialNeet2026SyllabusHasZeroDuplicatesAndCompleteStructure() {
        val chapters = NeetOfficialSyllabus.allChapters
        val stats = NeetOfficialSyllabus.stats()

        // Unique chapter IDs and chapter names
        val uniqueChapterIds = chapters.map { it.chapterId }.toSet()
        assertEquals("Duplicate chapter IDs found", chapters.size, uniqueChapterIds.size)

        val uniqueSubjectChapterNames = chapters.map { "${it.subject.key}:${it.chapterName.lowercase()}" }.toSet()
        assertEquals("Duplicate chapter names within subject", chapters.size, uniqueSubjectChapterNames.size)

        // Unique topic IDs
        val allTopics = chapters.flatMap { it.topics }
        val uniqueTopicIds = allTopics.map { it.topicId }.toSet()
        assertEquals("Duplicate topic IDs found", allTopics.size, uniqueTopicIds.size)

        // Structural validation
        chapters.forEach { chap ->
            assertTrue("Class must be 11 or 12 for ${chap.chapterId}", chap.classLevel == 11 || chap.classLevel == 12)
            assertTrue("Chapter ID must match Firestore ID rule: ${chap.chapterId}", Regex("^[a-zA-Z0-9_\\-]+$").matches(chap.chapterId))
            assertTrue("Official unit blank for ${chap.chapterId}", chap.officialUnit.isNotBlank())
            assertTrue("Chapter name blank for ${chap.chapterId}", chap.chapterName.isNotBlank())
            assertTrue("Topics missing for ${chap.chapterId}", chap.topics.isNotEmpty())
            assertTrue("Topics exceed Firestore list bound for ${chap.chapterId}", chap.topics.size <= 60)

            if (chap.subject == SyllabusSubject.CHEMISTRY) {
                assertTrue(
                    "Chemistry chapter must specify Physical/Inorganic/Organic: ${chap.chapterId}",
                    chap.chemistryBranch != ChemistryBranch.NONE
                )
            } else {
                assertEquals(ChemistryBranch.NONE, chap.chemistryBranch)
            }

            chap.topics.forEach { topic ->
                assertTrue("Topic title blank for ${topic.topicId}", topic.title.isNotBlank())
                assertTrue("Subtopics missing for ${topic.topicId}", topic.subtopics.isNotEmpty())
                topic.subtopics.forEach { sub ->
                    assertTrue("Subtopic blank in ${topic.topicId}", sub.isNotBlank())
                }
            }
        }

        // Subject breakdown assertions
        val phy = chapters.filter { it.subject == SyllabusSubject.PHYSICS }
        val chem = chapters.filter { it.subject == SyllabusSubject.CHEMISTRY }
        val bot = chapters.filter { it.subject == SyllabusSubject.BOTANY }
        val zoo = chapters.filter { it.subject == SyllabusSubject.ZOOLOGY }

        assertEquals(20, phy.size)
        assertEquals(20, chem.size)
        assertEquals(8, chem.count { it.chemistryBranch == ChemistryBranch.PHYSICAL })
        assertEquals(4, chem.count { it.chemistryBranch == ChemistryBranch.INORGANIC })
        assertEquals(8, chem.count { it.chemistryBranch == ChemistryBranch.ORGANIC })
        assertEquals(17, bot.size)
        assertEquals(14, zoo.size)
        assertEquals(71, stats.chapterCount)

        println(
            "NEET_2026_IMPORT_REPORT: chapters=${stats.chapterCount}, topics=${stats.topicCount}, " +
                "subtopics=${stats.subtopicCount}, class11=${stats.class11Chapters}, class12=${stats.class12Chapters}"
        )
    }
}
