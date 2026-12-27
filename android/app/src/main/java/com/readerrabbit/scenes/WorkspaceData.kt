package com.readerrabbit.scenes

/**
 * Transcribed verbatim from the original CD files in INST_32/:
 *  - DATA107A.MPS (bridge/labyrinth puzzle, "16 kg")
 *  - DATA109.MPS  (Julius Banana word problem)
 *  - DATA203.MPS  (graphic matching puzzle)
 *  - SORTER.MPS   (keep/trash sorter, valArray + shelf capacity)
 *
 * The MPS scripts reference resource IDs (e.g. 4964, 31410) that index into
 * the DF/GRP archives; those IDs are preserved here as documentation, but the
 * Android build uses the decoded audio/image assets.
 */
object WorkspaceData {

    enum class Grade(val label: String, val first: Int, val last: Int) {
        FIRST("1st Grade", 101, 119),
        SECOND("2nd Grade", 201, 219),
        THIRD("3rd Grade", 301, 319),
        FIFTH("5th Grade", 501, 519);

        companion object {
            fun of(id: Int): Grade? = entries.firstOrNull { id in it.first..it.last }
        }
    }

    data class Puzzle(
        val id: String,
        val workspace: Int,
        val promptLines: List<String>,
        val choices: List<String>,
        val correctIndex: Int, // 0-based; MPS setAnswer uses 1-based
        val rewardText: String
    )

    /** DATA107A.MPS: setAnswer 1 A 4964 B 4961 B 4962 B 4963; setPuzzleText 1 1 "16 kg". */
    val BRIDGE_107A = Puzzle(
        id = "107A",
        workspace = 107,
        promptLines = listOf("The bridge can hold 16 kg.", "Which rock is safe to carry?"),
        choices = listOf("Rock A (4964)", "Rock B (4961)", "Rock B (4962)", "Rock B (4963)"),
        correctIndex = 0,
        rewardText = "The bridge holds! The rabbit crosses safely!"
    )

    /**
     * DATA109.MPS: Julius Banana was mayor for 10 years and governor for 16 years.
     * How many years total? setAnswer 1 A 26 B 14 B 9 B 4 B 24.
     */
    val JULIUS_109 = Puzzle(
        id = "109",
        workspace = 109,
        promptLines = listOf(
            "Julius Banana was mayor for 10 years.",
            "Then he was governor for 16 years.",
            "How many years did Julius Banana serve in total?"
        ),
        choices = listOf("26", "14", "9", "4", "24"),
        correctIndex = 0,
        rewardText = "26 years! Great job!"
    )

    /** DATA203.MPS: setAnswer 1 A 1602 B 1603 B 1604 B 1605 B 1606; graphic 1601/1607. */
    val GRAPHIC_203 = Puzzle(
        id = "203",
        workspace = 203,
        promptLines = listOf("Find the picture that matches!"),
        choices = listOf("Picture 1602", "Picture 1603", "Picture 1604", "Picture 1605", "Picture 1606"),
        correctIndex = 0,
        rewardText = "That's the match!"
    )

    val PUZZLES = listOf(BRIDGE_107A, JULIUS_109, GRAPHIC_203)

    /**
     * SORTER.MPS: valArray = [1,0,1,1,0,0,1,0,1,0] (1 = keep, 0 = trash),
     * 10 words, shelf capacity 5, perfect score rewarded.
     */
    val SORTER_VAL_ARRAY = listOf(1, 0, 1, 1, 0, 0, 1, 0, 1, 0)
    val SORTER_WORDS = listOf("cat", "dog", "sun", "pig", "hen", "cow", "fox", "bee", "ant", "owl")
    const val SORTER_SHELF_CAPACITY = 5

    /** Reader word list (READER1/2 preview chain + 1st-grade vocabulary). */
    val READER_WORDS = listOf("cat", "dog", "sun", "pig", "hen", "cow", "fox", "bee", "ant", "owl",
        "book", "ball", "car", "hat", "cup", "red", "blue", "one", "two", "three")
}
