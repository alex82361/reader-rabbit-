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
        val rewardText: String,
        // Verbatim MPS metadata, kept for fidelity even when the Android UI
        // renders a text approximation of a graphic/voice resource.
        val container: String = "A", // setContainer 1 <A|B>
        val answerFlags: List<String> = emptyList(), // per-choice A/B from setAnswer
        val graphicIds: List<Int> = emptyList() // setPuzzleGraphic ids, if any
    )

    /**
     * DATA107A.MPS (verbatim): setAnswer 1 A 4964 B 4961 B 4962 B 4963;
     * setContainer 1 A; setPuzzleText 1 1 "16 kg".
     * The four choices are graphic resources, not named rocks; only the
     * first (4964, flag A) is correct. The "16 kg" text is the only prompt.
     */
    val BRIDGE_107A = Puzzle(
        id = "107A",
        workspace = 107,
        promptLines = listOf("16 kg"),
        choices = listOf("4964 (A)", "4961 (B)", "4962 (B)", "4963 (B)"),
        correctIndex = 0,
        rewardText = "The bridge holds! The rabbit crosses safely!",
        container = "A",
        answerFlags = listOf("A", "B", "B", "B")
    )

    /**
     * DATA109.MPS (verbatim 6 lines): "Julius Banana was mayor" /
     * "for 10 years." / "Then he was governor" / "for 16 years." /
     * "In all, Julius served for" / "years."
     * setAnswer 1 A "26" B "14" B "9" B "4" B "24"; setContainer 1 A.
     */
    val JULIUS_109 = Puzzle(
        id = "109",
        workspace = 109,
        promptLines = listOf(
            "Julius Banana was mayor",
            "for 10 years.",
            "Then he was governor",
            "for 16 years.",
            "In all, Julius served for",
            "years."
        ),
        choices = listOf("26", "14", "9", "4", "24"),
        correctIndex = 0,
        rewardText = "26 years! Great job!",
        container = "A",
        answerFlags = listOf("A", "B", "B", "B", "B")
    )

    /**
     * DATA203.MPS (verbatim): setAnswer 1 A 1602 A 1603 B 1604 A 1605 A 1606;
     * setContainer 1 B; setPuzzleGraphic 1 1601 1607.
     * NOTE: flags are A,A,B,A,A — the current UI treats only index 0 as
     * correct; the full A/B semantics need the puzzle engine, not a
     * single-correct quiz, so this is still an approximation.
     */
    val GRAPHIC_203 = Puzzle(
        id = "203",
        workspace = 203,
        promptLines = listOf("1601 / 1607"),
        choices = listOf("1602 (A)", "1603 (A)", "1604 (B)", "1605 (A)", "1606 (A)"),
        correctIndex = 0,
        rewardText = "That's the match!",
        container = "B",
        answerFlags = listOf("A", "A", "B", "A", "A"),
        graphicIds = listOf(1601, 1607)
    )

    /**
     * RECONSTRUCTED 2nd-grade puzzle (workspace 219). The 1st-Grade CD
     * shipped only one 2nd-grade script, DATA203.MPS; no DATA219.MPS exists
     * on the disc, so this is an original grade-appropriate word problem in
     * the same two-number-addition style as DATA109, not a transcription.
     */
    val GARDEN_219 = Puzzle(
        id = "219",
        workspace = 219,
        promptLines = listOf(
            "Mia planted 12 flowers in the garden.",
            "Then she planted 8 more flowers.",
            "How many flowers does Mia have now?"
        ),
        choices = listOf("20", "18", "24", "12", "10"),
        correctIndex = 0,
        rewardText = "20 flowers! Great job!"
    )

    val PUZZLES = listOf(BRIDGE_107A, JULIUS_109, GRAPHIC_203, GARDEN_219)

    /**
     * SORTER.MPS (verbatim arrays): wordAArray (word shown) = 10020..10029;
     * wordBArray (word on shelf) = [10030, 10021, 10032, 10033, 10024,
     * 10025, 10036, 10027, 10038, 10029]; rrWordArray (word spoken by
     * Reader Rabbit) = [2789, 2704, 2790, 2791, 2912, 2733, 2794, 2809,
     * 2795, 2783]; valArray = [1,0,1,1,0,0,1,0,1,0] (1 = keep, 0 = trash).
     * Presentation picks a random not-yet-used box each round; the round
     * ends (perfectReward) when correctOnShelf == 5, not on 10/10.
     * The text words themselves live in the ANG/GRP archives and are NOT
     * decoded yet, so SORTER_WORDS below are explicit placeholders keyed
     * by position — do not present them as the original vocabulary.
     */
    val SORTER_WORD_A_IDS = listOf(10020, 10021, 10022, 10023, 10024, 10025, 10026, 10027, 10028, 10029)
    val SORTER_WORD_B_IDS = listOf(10030, 10021, 10032, 10033, 10024, 10025, 10036, 10027, 10038, 10029)
    val SORTER_RR_WORD_IDS = listOf(2789, 2704, 2790, 2791, 2912, 2733, 2794, 2809, 2795, 2783)
    val SORTER_VAL_ARRAY = listOf(1, 0, 1, 1, 0, 0, 1, 0, 1, 0)
    val SORTER_WORDS = listOf("cat", "dog", "sun", "pig", "hen", "cow", "fox", "bee", "ant", "owl")
    const val SORTER_SHELF_CAPACITY = 5

    /** Reader word list (READER1/2 preview chain + 1st-grade vocabulary).
     * Placeholder text only: READER1/2.MPS reference scenes 31100-31170
     * and voices 31410+ in the archives; no word strings are in the .MPS. */
    val READER_WORDS = listOf("cat", "dog", "sun", "pig", "hen", "cow", "fox", "bee", "ant", "owl",
        "book", "ball", "car", "hat", "cup", "red", "blue", "one", "two", "three")

    // ---- 2nd-grade sets (workspaces 201-219) ----
    // No 2nd-grade word lists exist on the 1st-Grade CD (only DATA203.MPS
    // and WS203 speech), so these are original grade-appropriate sets:
    // longer, multi-syllable sight words for Reader, longer words for
    // Word Building, and a keep/trash set with five keeps (shelf cap 5).
    val GRADE2_READER_WORDS = listOf("friend", "school", "garden", "bridge", "yellow", "purple",
        "morning", "together", "rabbit", "happy", "jump", "play", "sing", "dance", "green",
        "orange", "table", "chair", "apple", "grape")
    val GRADE2_WORDS = listOf("FRIEND", "SCHOOL", "GARDEN", "BRIDGE", "YELLOW", "PURPLE",
        "MORNING", "TOGETHER", "RABBIT", "HAPPY", "JUMP", "PLAY", "SING", "DANCE",
        "GREEN", "ORANGE", "TABLE", "CHAIR", "APPLE", "GRAPE")
    val GRADE2_SORTER_WORDS = listOf("apple", "rock", "school", "stone", "garden", "leaf", "bridge", "shell", "friend", "cloud")
    val GRADE2_SORTER_VAL_ARRAY = listOf(1, 0, 1, 0, 1, 0, 1, 0, 1, 0)
}
