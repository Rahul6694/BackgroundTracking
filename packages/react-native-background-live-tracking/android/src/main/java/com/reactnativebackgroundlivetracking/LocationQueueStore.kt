package com.reactnativebackgroundlivetracking

import android.content.Context
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal class LocationQueueStore(context: Context) {
  private val file = File(context.filesDir, "rn_blt_location_queue.jsonl")
  private val lock = ReentrantLock()
  private val maxLines = 2000

  fun enqueue(line: String) {
    lock.withLock {
      if (!file.exists()) {
        file.createNewFile()
      }
      val lines = file.readLines().toMutableList()
      lines.add(line)
      while (lines.size > maxLines) {
        lines.removeAt(0)
      }
      file.writeText(lines.joinToString("\n") + if (lines.isNotEmpty()) "\n" else "")
    }
  }

  /**
   * Attempts to process queued payloads. [processor] returns true if the entry was delivered.
   */
  fun drain(processor: (String) -> Boolean): Int {
    lock.withLock {
      if (!file.exists() || file.length() == 0L) return 0
      val lines = file.readLines()
      if (lines.isEmpty()) return 0
      val remaining = mutableListOf<String>()
      var sent = 0
      for (line in lines) {
        if (line.isBlank()) continue
        if (processor(line)) {
          sent++
        } else {
          remaining.add(line)
        }
      }
      if (remaining.isEmpty()) {
        file.delete()
      } else {
        file.writeText(remaining.joinToString("\n") + "\n")
      }
      return sent
    }
  }
}
