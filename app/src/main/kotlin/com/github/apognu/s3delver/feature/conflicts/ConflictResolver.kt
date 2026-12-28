package com.github.apognu.s3delver.feature.conflicts

import com.github.apognu.s3delver.data.s3.ConflictChoice
import com.github.apognu.s3delver.data.s3.ObjectPath
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ConflictPrompt(val path: String, val others: Int) {
  val name: String
    get() = ObjectPath.name(path)
}

private data class Answer(val choice: ConflictChoice, val all: Boolean)

class ConflictResolver {
  private val mutablePrompt = MutableStateFlow<ConflictPrompt?>(null)
  private var pending: CompletableDeferred<Answer?>? = null

  val prompt: StateFlow<ConflictPrompt?> = mutablePrompt.asStateFlow()

  suspend fun ask(paths: List<String>): Map<String, ConflictChoice>? {
    val choices = mutableMapOf<String, ConflictChoice>()

    try {
      paths.forEachIndexed { index, path ->
        val answer = CompletableDeferred<Answer?>().also { pending = it }

        mutablePrompt.value = ConflictPrompt(path, others = paths.size - index - 1)

        val (choice, all) = answer.await() ?: return null

        if (all) {
          return choices + paths.drop(index).associateWith { choice }
        }

        choices[path] = choice
      }

      return choices
    } finally {
      pending = null
      mutablePrompt.value = null
    }
  }

  fun choose(choice: ConflictChoice, all: Boolean) {
    pending?.complete(Answer(choice, all))
  }

  fun cancel() {
    pending?.complete(null)
  }
}
