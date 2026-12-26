package io.github.faiqunnabil.fleureau.animal

import androidx.annotation.StringRes
import io.github.faiqunnabil.fleureau.R

enum class Species(@param:StringRes val label: Int) {
    CAT(R.string.species_cat),
    HAMSTER(R.string.species_hamster)
}

enum class Coat(@param:StringRes val label: Int) {
    WHITE(R.string.coat_white),
    BLACK(R.string.coat_black),
    GRAY(R.string.coat_gray),
    CREAM(R.string.coat_cream),
    LILAC(R.string.coat_lilac),
    ORANGE_WHITE(R.string.coat_orange_white),
    BLACK_WHITE(R.string.coat_black_white),
    CALICO(R.string.coat_calico),
    BROWN_TABBY(R.string.coat_brown_tabby),
    ORANGE_TABBY(R.string.coat_orange_tabby),
    GRAY_TABBY(R.string.coat_gray_tabby),
    SEAL(R.string.coat_seal),
    BLUE(R.string.coat_blue),
    RED(R.string.coat_red),
    BROWN(R.string.coat_brown),
    ORANGE(R.string.coat_orange),
    SILVER(R.string.coat_silver),
    GOLDEN(R.string.coat_golden),
    SNOW(R.string.coat_snow),
    PINK(R.string.coat_pink),
    PATCHED(R.string.coat_patched),
    AGOUTI(R.string.coat_agouti),
    ARGENTE(R.string.coat_argente),
    OPAL(R.string.coat_opal),
    SAPPHIRE(R.string.coat_sapphire),
    PEARL(R.string.coat_pearl),
    GOLD(R.string.coat_gold),
    SAND(R.string.coat_sand),
    DARK_BROWN(R.string.coat_dark_brown),
    WHITE_PATCHED(R.string.coat_white_patched)
}

enum class Breed(val species: Species, @param:StringRes val label: Int, vararg val coats: Coat) {
    PERSIAN(
        Species.CAT,
        R.string.breed_persian,
        Coat.WHITE,
        Coat.BLACK,
        Coat.GRAY,
        Coat.CREAM,
        Coat.LILAC,
        Coat.ORANGE_WHITE
    ),
    DOMESTIC(
        Species.CAT,
        R.string.breed_domestic,
        Coat.ORANGE_WHITE,
        Coat.BLACK_WHITE,
        Coat.CALICO,
        Coat.BROWN_TABBY,
        Coat.ORANGE_TABBY,
        Coat.GRAY_TABBY,
        Coat.BLACK,
        Coat.WHITE
    ),
    SIAMESE(
        Species.CAT,
        R.string.breed_siamese,
        Coat.SEAL,
        Coat.BLUE,
        Coat.LILAC,
        Coat.RED
    ),
    ANGORA(
        Species.CAT,
        R.string.breed_angora,
        Coat.WHITE,
        Coat.BLACK,
        Coat.CREAM,
        Coat.GRAY
    ),
    RAGDOLL(
        Species.CAT,
        R.string.breed_ragdoll,
        Coat.SEAL,
        Coat.BLUE,
        Coat.LILAC,
        Coat.CREAM
    ),
    MAINE_COON(
        Species.CAT,
        R.string.breed_maine_coon,
        Coat.BROWN,
        Coat.ORANGE,
        Coat.SILVER,
        Coat.BLACK
    ),
    BRITISH_SHORTHAIR(
        Species.CAT,
        R.string.breed_british_shorthair,
        Coat.BLUE,
        Coat.BROWN,
        Coat.CREAM,
        Coat.LILAC,
        Coat.WHITE,
        Coat.GOLDEN
    ),
    SCOTTISH_FOLD(
        Species.CAT,
        R.string.breed_scottish_fold,
        Coat.GRAY,
        Coat.CREAM,
        Coat.WHITE,
        Coat.SILVER,
        Coat.ORANGE_WHITE
    ),
    BENGAL(
        Species.CAT,
        R.string.breed_bengal,
        Coat.BROWN,
        Coat.SNOW,
        Coat.SILVER
    ),
    SPHYNX(
        Species.CAT,
        R.string.breed_sphynx,
        Coat.PINK,
        Coat.GRAY,
        Coat.CREAM,
        Coat.PATCHED
    ),
    CAMPBELL(
        Species.HAMSTER,
        R.string.breed_campbell,
        Coat.AGOUTI,
        Coat.WHITE,
        Coat.BLACK,
        Coat.ARGENTE,
        Coat.OPAL
    ),
    WINTER_WHITE(
        Species.HAMSTER,
        R.string.breed_winter_white,
        Coat.GRAY,
        Coat.SAPPHIRE,
        Coat.PEARL,
        Coat.WHITE
    ),
    SYRIAN(
        Species.HAMSTER,
        R.string.breed_syrian,
        Coat.GOLD,
        Coat.CREAM,
        Coat.WHITE,
        Coat.BROWN,
        Coat.BLACK,
        Coat.PATCHED
    ),
    LONG_HAIRED_SYRIAN(
        Species.HAMSTER,
        R.string.breed_long_haired_syrian,
        Coat.GOLD,
        Coat.CREAM,
        Coat.WHITE,
        Coat.GRAY,
        Coat.PATCHED
    ),
    ROBOROVSKI(
        Species.HAMSTER,
        R.string.breed_roborovski,
        Coat.SAND,
        Coat.WHITE,
        Coat.DARK_BROWN,
        Coat.CREAM
    ),
    CHINESE_HAMSTER(
        Species.HAMSTER,
        R.string.breed_chinese_hamster,
        Coat.BROWN,
        Coat.WHITE_PATCHED,
        Coat.BLACK
    )
}

enum class Pose(val suffix: String, val aspectRatio: Float) {
    SITTING("sit", 1f),
    LOUNGING("lounge", 360f / 264f),
    LOUNGING_HAPPY("lounge_happy", 360f / 264f)
}

data class Animal(val breed: Breed, val coat: Coat = breed.coats.first()) {
    init {
        require(coat in breed.coats) { "$breed has no $coat" }
    }

    val key: String get() = "${breed.name}/${coat.name}"

    fun asset(pose: Pose): String = "animals/${breed.name}_${coat.name}_${pose.suffix}.webp".lowercase()

    companion object {
        fun ofKey(key: String?): Animal? {
            val (breedName, coatName) = key?.split('/')?.takeIf { it.size == 2 } ?: return null
            val breed = Breed.entries.find { it.name == breedName } ?: return null
            return breed.coats.find { it.name == coatName }?.let { Animal(breed, it) }
        }
    }
}
