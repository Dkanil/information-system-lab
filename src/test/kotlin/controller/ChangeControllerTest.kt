package controller

import org.mockito.Mockito.mockConstruction
import org.mockito.kotlin.*
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import java.util.function.Consumer
import kotlin.test.*

class ChangeControllerTest {
  @Test fun `subscribe creates a nonexpiring emitter and sends the ready event`() {
    val controller = ChangeController()
    val arguments = mutableListOf<Any?>()
    val event = argumentCaptor<SseEmitter.SseEventBuilder>()
    mockConstruction(SseEmitter::class.java) { _, context -> arguments.addAll(context.arguments()) }.use { emitters ->

      val result = controller.subscribe()

      assertSame(emitters.constructed().single(), result)
      assertEquals(0L, arguments.single())
      verify(result).onCompletion(any())
      verify(result).onTimeout(any())
      verify(result).onError(any())
      verify(result).send(event.capture())
      assertEquals("event:ready\ndata:refresh\n\n", event.firstValue.build().joinToString("") { it.data.toString() })
    }
  }

  @Test fun `change broadcasts the changed event to every subscriber`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java).use {
      val first = controller.subscribe()
      val second = controller.subscribe()
      val events = argumentCaptor<SseEmitter.SseEventBuilder>()
      clearInvocations(first, second)

      controller.changed()

      verify(first).send(events.capture())
      verify(second).send(events.capture())
      events.allValues.forEach { assertEquals("event:changed\ndata:refresh\n\n", it.build().joinToString("") { item -> item.data.toString() }) }
    }
  }

  @Test fun `heartbeat broadcasts the heartbeat event to every subscriber`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java).use {
      val first = controller.subscribe()
      val second = controller.subscribe()
      val events = argumentCaptor<SseEmitter.SseEventBuilder>()
      clearInvocations(first, second)

      controller.heartbeat()

      verify(first).send(events.capture())
      verify(second).send(events.capture())
      events.allValues.forEach { assertEquals("event:heartbeat\ndata:refresh\n\n", it.build().joinToString("") { item -> item.data.toString() }) }
    }
  }

  @Test fun `completion removes the client`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java).use {
      val client = controller.subscribe()
      val callback = argumentCaptor<Runnable>()
      verify(client).onCompletion(callback.capture())
      clearInvocations(client)

      callback.firstValue.run()
      controller.changed()

      verifyNoInteractions(client)
    }
  }

  @Test fun `timeout removes the client`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java).use {
      val client = controller.subscribe()
      val callback = argumentCaptor<Runnable>()
      verify(client).onTimeout(callback.capture())
      clearInvocations(client)

      callback.firstValue.run()
      controller.heartbeat()

      verifyNoInteractions(client)
    }
  }

  @Test fun `error callback removes the client`() {
    val controller = ChangeController()
    val failure = IOException("Disconnected")
    mockConstruction(SseEmitter::class.java).use {
      val client = controller.subscribe()
      val callback = argumentCaptor<Consumer<Throwable>>()
      verify(client).onError(callback.capture())
      clearInvocations(client)

      callback.firstValue.accept(failure)
      controller.changed()

      verifyNoInteractions(client)
    }
  }

  @Test fun `failed delivery completes only the broken client and continues broadcasting`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java).use {
      val broken = controller.subscribe()
      val working = controller.subscribe()
      doThrow(IOException("Disconnected")).whenever(broken).send(any<SseEmitter.SseEventBuilder>())
      clearInvocations(broken, working)

      controller.changed()
      controller.heartbeat()

      verify(broken, times(1)).send(any<SseEmitter.SseEventBuilder>())
      verify(broken).complete()
      verify(working, times(2)).send(any<SseEmitter.SseEventBuilder>())
    }
  }

  @Test fun `failure while sending ready removes the new subscriber`() {
    val controller = ChangeController()
    mockConstruction(SseEmitter::class.java) { emitter, _ ->
      doThrow(IOException("Disconnected")).whenever(emitter).send(any<SseEmitter.SseEventBuilder>())
    }.use { construction ->
      val client = controller.subscribe()
      controller.changed()
      controller.heartbeat()

      assertSame(construction.constructed().single(), client)
      verify(client, times(1)).send(any<SseEmitter.SseEventBuilder>())
      verify(client).complete()
    }
  }

  @Test fun `broadcasts accept an empty subscriber list`() {
    val controller = ChangeController()

    val result = runCatching { controller.changed(); controller.heartbeat() }

    assertTrue(result.isSuccess)
  }
}
