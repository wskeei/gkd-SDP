package io.github.wskeei.swipegap.db

import org.junit.Assert.assertNotNull
import org.junit.Test

class DigitalSelfDisciplineLockDaoContractTest {
    @Test
    fun activeLockQueryContractExists() {
        assertNotNull(DigitalSelfDisciplineLockDao::hasAnyActiveLock)
    }
}
