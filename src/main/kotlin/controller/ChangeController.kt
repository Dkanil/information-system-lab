package controller

import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.transaction.event.TransactionalEventListener
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import routes.ApiRoutes
import service.DataChanged
import java.util.concurrent.CopyOnWriteArraySet

@RestController
class ChangeController {
  private val clients = CopyOnWriteArraySet<SseEmitter>()

  @GetMapping(ApiRoutes.EVENTS, produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
  fun subscribe(): SseEmitter {
    val client = SseEmitter(0L)
    clients.add(client)
    client.onCompletion { clients.remove(client) }
    client.onTimeout { clients.remove(client) }
    client.onError { clients.remove(client) }
    send(client, "ready")
    return client
  }

  @TransactionalEventListener(DataChanged::class)
  fun changed() {
    clients.forEach { send(it, "changed") }
  }

  @Scheduled(fixedDelay = 25000)
  fun heartbeat() {
    clients.forEach { send(it, "heartbeat") }
  }

  private fun send(client: SseEmitter, name: String) {
    try {
      client.send(SseEmitter.event().name(name).data("refresh"))
    } catch (_: Exception) {
      clients.remove(client)
      client.complete()
    }
  }
}
