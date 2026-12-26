package io.github.faiqunnabil.fleureau.animal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnimalTest {
    private val all = Breed.entries.flatMap { breed -> breed.coats.map { Animal(breed, it) } }

    @Test
    fun `every animal has its pictures and no picture is left over`() {
        val expected = all.flatMap { animal -> Pose.entries.map { animal.asset(it).removePrefix("animals/") } }
        assertEquals(expected.sorted(), File("src/main/assets/animals").list().orEmpty().sorted())
        assertEquals(75, all.size)
    }

    @Test
    fun `an animal survives being stored`() {
        assertEquals(all, all.map { Animal.ofKey(it.key) })
        listOf(null, "", "CAT", "BENGAL/PINK", "DOG/WHITE").forEach { assertNull(Animal.ofKey(it)) }
    }
}
