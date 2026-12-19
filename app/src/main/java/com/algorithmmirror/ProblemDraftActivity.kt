package com.algorithmmirror

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.ProblemInputError
import com.algorithmmirror.ui.MirrorTheme
import com.algorithmmirror.ui.ProblemDraftScreen

internal sealed interface ProblemPage {
    data class Editing(val original: String, val text: String, val shared: Boolean) : ProblemPage
    data class Saved(val text: String?) : ProblemPage
    data class Rejected(val error: ProblemInputError) : ProblemPage
}

internal class ProblemDraftState : ViewModel() {
    val paper = PaperSession()
    override fun onCleared() = paper.close()
    var page by mutableStateOf<ProblemPage?>(null)
}

class ProblemDraftActivity : ComponentActivity() {
    private val state by viewModels<ProblemDraftState>()
    private val store by lazy { LearningStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (state.page == null) {
            // A process killed during external capture can leave one private temporary JPEG.
            java.io.File(cacheDir, "problem-camera").listFiles()?.filter {
                it.isFile && it.name.startsWith("paper") && it.extension == "jpg"
            }?.forEach { it.delete() }
            val received = intent.getStringExtra(PREVIEW).takeIf { savedInstanceState?.getBoolean(COMPLETED) != true }
            val failure = ProblemInputError.entries.firstOrNull { it.name == intent.getStringExtra(SHARE_ERROR) }
            state.page = when {
                received != null -> ProblemPage.Editing(received, received, shared = true)
                failure != null -> ProblemPage.Rejected(failure)
                else -> ProblemPage.Saved(store.problemDraft())
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.rgb(11, 17, 26)),
        )
        setContent {
            MirrorTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        ProblemDraftScreen(
                            page = checkNotNull(state.page),
                            paper = state.paper,
                            onLesson = { kind ->
                                setResult(RESULT_OK, Intent().putExtra(LESSON, kind.name))
                                finish()
                            },
                            currentSaved = store::problemDraft,
                            onPage = { state.page = it },
                            onSave = {
                                store.saveProblemDraft(it)
                                state.page = ProblemPage.Saved(it)
                            },
                            onClear = {
                                store.clearProblemDraft()
                                state.page = ProblemPage.Saved(null)
                            },
                            onClose = ::finish,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (state.page is ProblemPage.Saved) state.page = ProblemPage.Saved(store.problemDraft())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(COMPLETED, (state.page as? ProblemPage.Editing)?.shared != true)
        super.onSaveInstanceState(outState)
    }

    companion object {
        internal const val LESSON = "paper_lesson"
        internal const val PREVIEW = "com.algorithmmirror.extra.PROBLEM_PREVIEW"
        internal const val SHARE_ERROR = "com.algorithmmirror.extra.PROBLEM_SHARE_ERROR"
        private const val COMPLETED = "problem_preview_completed"
    }
}
