package controller

import kotlin.test.*

class HealthControllerTest {
  @Test fun `health reports a running application`() {
    val controller = HealthController()

    val result = controller.health()

    assertEquals(mapOf("status" to "UP"), result)
  }
}
