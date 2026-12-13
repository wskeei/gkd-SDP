package li.songe.selector

import kotlin.test.Test
import kotlin.test.assertFailsWith

class TypeUnitTest {

    @Test
    fun snapshotIdsRequireWebFields() {
        val selector = Selector.parse("[_id=15]")
        selector.checkType(initDefaultTypeInfo(webField = true).globalType)
        assertFailsWith<UnknownIdentifierException> {
            selector.checkType(initDefaultTypeInfo().globalType)
        }
    }
}
