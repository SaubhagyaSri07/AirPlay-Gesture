package app.airplay.music

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline

/** Player indices in the order they will play, which differs from the stored order while shuffling. */
internal fun Timeline.playOrder(shuffle: Boolean): List<Int> = buildList {
    var index = getFirstWindowIndex(shuffle)
    while (index != C.INDEX_UNSET) {
        add(index)
        index = getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
    }
}

internal fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** Everything in random order, but starting with the song that is playing. */
internal fun shuffledFrom(current: Int, count: Int): List<Int> =
    if (current !in 0 until count) (0 until count).shuffled()
    else listOf(current) + (0 until count).filter { it != current }.shuffled()
