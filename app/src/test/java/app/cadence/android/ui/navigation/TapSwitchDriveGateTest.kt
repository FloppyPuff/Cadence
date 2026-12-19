package app.cadence.android.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapSwitchDriveGateTest {

    @Test
    fun `cancelled old tap job cannot clear newly started tap driven flag`() {
        val gate = TapSwitchDriveGate()
        val firstToken = gate.beginTapDriven()
        assertTrue(gate.isDriven)
        assertTrue(gate.isCurrent(firstToken))

        // 连续快点：新点击同步自增序号并保持跟随态
        val secondToken = gate.beginTapDriven()
        assertTrue(gate.isDriven)
        assertEquals(firstToken + 1L, secondToken)

        // 被取消的旧协程在下一帧执行 finally：序号已过期，绝不能误清新标志
        gate.release(firstToken)
        assertTrue("old cancelled job must not clear new tap drive", gate.isDriven)
        assertFalse(gate.isCurrent(firstToken))
        assertTrue(gate.isCurrent(secondToken))

        // 当前任务正常结束才允许释放
        gate.release(secondToken)
        assertFalse(gate.isDriven)
    }

    @Test
    fun `rapid triple tap keeps only latest token current`() {
        val gate = TapSwitchDriveGate()
        val t1 = gate.beginTapDriven()
        val t2 = gate.beginTapDriven()
        val t3 = gate.beginTapDriven()
        gate.release(t1)
        gate.release(t2)
        assertTrue(gate.isDriven)
        assertTrue(gate.isCurrent(t3))
        assertFalse(gate.isCurrent(t1))
        assertFalse(gate.isCurrent(t2))
        gate.release(t3)
        assertFalse(gate.isDriven)
    }

    @Test
    fun `user interception or drag release invalidates in-flight tap token`() {
        val gate = TapSwitchDriveGate()
        val tapToken = gate.beginTapDriven()

        val interceptToken = gate.invalidateForInterception()
        assertFalse(gate.isDriven)
        assertFalse(gate.isCurrent(tapToken))
        // 被取消的点击任务 finally 不能影响后续状态
        gate.release(tapToken)
        assertFalse(gate.isDriven)

        // 新的非点击（拖拽松手）任务同样使旧拦截令牌失效
        val dragToken = gate.beginNonTapDriven()
        assertFalse(gate.isDriven)
        assertFalse(gate.isCurrent(interceptToken))
        gate.release(dragToken)
        assertFalse(gate.isDriven)
    }
}
