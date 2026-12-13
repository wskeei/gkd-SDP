package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.data.RawSubscription.RawApp
import io.github.wskeei.swipegap.data.RawSubscription.RawAppGroup
import io.github.wskeei.swipegap.util.toJson5String
import kotlinx.serialization.json.jsonObject
import li.songe.json5.Json5
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RuleGroupTransferTest {
    private fun group(key: Int, name: String, vararg links: Int): RawAppGroup =
        RawSubscription.parseAppGroup(
            Json5.parseToJson5Element(
                """{key: $key, name: '$name', rules: [{matches: '[text="$name"]'}]}"""
            ).jsonObject,
        ).copy(scopeKeys = links.toList().ifEmpty { null })

    private fun roundTrip(vararg groups: Pair<Long, RawAppGroup>): List<RawAppGroup> {
        val app = RawApp("example.app", null, prepareAppGroupsForCopy(groups.toList()))
        return parseInput(toJson5String(app))
    }

    private fun parseInput(text: String): List<RawAppGroup> =
        RawSubscription.parseApp(Json5.parseToJson5Element(text).jsonObject.fillRuleGroupKeys(0)).groups

    @Test
    fun combinedCopyAndPasteRetainAllGroupsAndRemapLinksAtBothSteps() {
        val first = group(5, "First")
        val second = group(5, "Second", 6, 5, 11)
        val linked = group(6, "Linked", 5)
        val copied = roundTrip(1L to first, 2L to second, 2L to linked)
        assertEquals(
            listOf(first, second.copy(key = 6, scopeKeys = listOf(7)), linked.copy(key = 7, scopeKeys = listOf(6))),
            copied,
        )

        val existing = listOf(group(6, "Existing"), group(11, "External"))
        assertEquals(
            listOf(first, second.copy(key = 12, scopeKeys = listOf(7)), linked.copy(key = 7, scopeKeys = listOf(12))),
            prepareAppGroupsForAppend(existing, copied),
        )
    }

    @Test
    fun combinedCopyDoesNotLinkUnrelatedSubscriptionsEvenWithoutCollisions() {
        val first = group(1, "First", 7)
        val unrelated = group(7, "Unrelated")
        assertEquals(
            listOf(first.copy(scopeKeys = emptyList()), unrelated),
            roundTrip(1L to first, 2L to unrelated),
        )
    }

    @Test
    fun conflictingSelfReferenceStaysSelfAndDistinctDestinationReferenceSurvives() {
        val original = group(0, "Incoming", 0, 1)
        val existing = listOf(group(0, "Existing"), group(1, "Linked"))
        assertEquals(
            listOf(original.copy(key = 2, scopeKeys = listOf(2, 1))),
            prepareAppGroupsForAppend(existing, roundTrip(1L to original)),
        )
    }

    @Test
    fun appendReservesEachAcceptedKeyEvenIfItWasNotInitiallyInTheDestination() {
        val incoming = listOf(group(1, "First", 0), group(0, "Second", 1))
        val result = prepareAppGroupsForAppend(listOf(group(0, "Existing")), incoming)
        assertEquals(listOf(1, 2), result.map { it.key })
        assertEquals(listOf(listOf(2), listOf(1)), result.map { it.scopeKeys })
    }

    @Test
    fun bothTransfersSkipOccupiedKeysAtTheIntegerBoundary() {
        val high = group(Int.MAX_VALUE, "High")
        val other = group(Int.MAX_VALUE, "Other", Int.MIN_VALUE)
        val low = group(Int.MIN_VALUE, "Low", Int.MAX_VALUE)
        val copied = roundTrip(1L to high, 2L to other, 2L to low)
        assertEquals(listOf(Int.MAX_VALUE, Int.MIN_VALUE, Int.MIN_VALUE + 1), copied.map { it.key })
        assertEquals(listOf(Int.MIN_VALUE + 1), copied[1].scopeKeys)
        assertEquals(listOf(Int.MIN_VALUE), copied[2].scopeKeys)
        val result = prepareAppGroupsForAppend(listOf(high, low), listOf(other))
        assertEquals(Int.MIN_VALUE + 1, result.single().key)
        assertEquals(listOf(Int.MIN_VALUE), result.single().scopeKeys)
    }

    @Test
    fun missingKeysAreUniqueAndDoNotDisplaceExplicitKeysLaterInTheInput() {
        val groups = parseInput(
            """{id:'example.app', groups:[{name:'A'}, {name:'B', key:0}, {name:'C'}]}"""
        )
        assertEquals(listOf(1, 0, 2), groups.map { it.key })
        val edited = Json5.parseToJson5Element("""{name:'Single'}""").jsonObject.fillRuleGroupKeys(9)
        assertEquals(9, RawSubscription.parseAppGroup(edited).key)
    }

    @Test
    fun duplicateIdentitiesAreRejectedRatherThanSilentlyDiscarded() {
        val first = group(4, "First")
        val second = group(4, "Second")
        assertThrows(IllegalStateException::class.java) {
            prepareAppGroupsForCopy(listOf(1L to first, 1L to second))
        }
        assertThrows(IllegalStateException::class.java) {
            prepareAppGroupsForCopy(listOf(1L to first, 2L to first, 1L to second))
        }
        assertThrows(IllegalStateException::class.java) {
            prepareAppGroupsForAppend(emptyList(), listOf(first, second))
        }
    }

    @Test
    fun ambiguousKeysAndNamesAreRejectedBeforeWriting() {
        assertThrows(IllegalStateException::class.java) {
            parseInput("""{id:'example.app', groups:[{key:0, name:'A'}, {key:0, name:'B'}]}""")
        }
        val first = group(0, "Same")
        val second = group(0, "Same")
        val copied = roundTrip(1L to first, 2L to second)
        assertEquals(2, copied.size)
        assertThrows(IllegalStateException::class.java) {
            prepareAppGroupsForAppend(emptyList(), copied)
        }
        assertThrows(IllegalStateException::class.java) {
            prepareAppGroupsForAppend(listOf(first), listOf(second))
        }
    }
}
