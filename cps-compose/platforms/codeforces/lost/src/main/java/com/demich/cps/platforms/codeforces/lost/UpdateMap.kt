package com.demich.cps.platforms.codeforces.lost

internal inline fun <K, V: Any> MutableCollection<MutableMap.MutableEntry<K, V>>.replaceValues(
    transform: (K, V) -> V?
) {
    removeAllInline {
        val newValue = transform(it.key, it.value)
        if (newValue == null) true
        else {
            it.setValue(newValue)
            false
        }
    }
}

internal inline fun MutableMap<Int, CodeforcesLostEntry>.replaceValues(
    transform: (CodeforcesLostEntry) -> CodeforcesLostEntry?
) {
    entries.replaceValues { id, it -> transform(it) }
}

internal inline fun <reified V: CodeforcesLostEntry> MutableMap<Int, CodeforcesLostEntry>.replaceValuesOf(
    transform: (V) -> CodeforcesLostEntry?
) {
    replaceValues {
        if (it is V) transform(it)
        else it
    }
}

internal inline fun <reified V: CodeforcesLostEntry> MutableMap<Int, CodeforcesLostEntry>.removeValuesOf(
    predicate: (V) -> Boolean
) {
    replaceValuesOf<V> {
        if (predicate(it)) null else it
    }
}

internal fun MutableMap<Int, CodeforcesLostEntry>.put(entry: CodeforcesLostEntry) {
    put(key = entry.blogEntryId, value = entry)
}

internal fun MutableMap<Int, CodeforcesLostEntry>.upsert(entry: CodeforcesLostEntry) {
    val saved = get(entry.blogEntryId)
    if (saved == null) {
        put(entry = entry)
    } else {
        put(entry = merge(saved, entry))
    }
}

private fun merge(a: CodeforcesLostEntry, b: CodeforcesLostEntry): CodeforcesLostEntry {
    require(a.blogEntryId == b.blogEntryId) { "merge entries with different ids" }

    val userTag = b.authorUserTag ?: a.authorUserTag

    return when (b) {
        is CodeforcesLostBlogEntry -> b.copy(authorUserTag = userTag)
        is CodeforcesLostBlogEntryFresh -> when (a) {
            is CodeforcesLostBlogEntry -> a.copy(blogEntry = b.blogEntry, authorUserTag = userTag)
            is CodeforcesLostBlogEntryFresh, is CodeforcesLostBlogEntrySuspect -> b.copy(authorUserTag = userTag)
        }
        is CodeforcesLostBlogEntrySuspect -> when (a) {
            is CodeforcesLostBlogEntry -> a.copy(authorUserTag = userTag)
            is CodeforcesLostBlogEntryFresh -> a.copy(authorUserTag = userTag)
            is CodeforcesLostBlogEntrySuspect -> b.copy(authorUserTag = userTag)
        }
    }
}


// based on std removeAll
private inline fun <T> MutableIterable<T>.removeAllInline(predicate: (T) -> Boolean) {
    with(iterator()) {
        while (hasNext())
            if (predicate(next())) {
                remove()
            }
    }
}