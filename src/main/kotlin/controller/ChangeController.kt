package controller

import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.context.event.EventListener
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import service.DataChanged
import java.util.concurrent.CopyOnWriteArraySet

@RestController
class ChangeController {
  private val clients = CopyOnWriteArraySet<SseEmitter>()

  @GetMapping("/api/events", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
  fun subscribe(): SseEmitter {
    val client = SseEmitter(0L)
    clients.add(client)
    client.onCompletion { clients.remove(client) }
    client.onTimeout { clients.remove(client) }
    client.onError { clients.remove(client) }
    send(client, "ready")
    return client
  }

  @EventListener(DataChanged::class)
  fun changed() {
    // An import creates several objects per row. Refresh each client once after the whole commit.
    if (TransactionSynchronizationManager.getSynchronizations().none { it is ChangeNotification }) {
      TransactionSynchronizationManager.registerSynchronization(ChangeNotification())
    }
  }

  private inner class ChangeNotification : TransactionSynchronization {
    override fun afterCommit() {
      clients.forEach { send(it, "changed") }
    }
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
