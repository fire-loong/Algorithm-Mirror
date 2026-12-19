package com.algorithmmirror

import android.app.Activity
import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import com.algorithmmirror.experiment.ProblemInputError
import com.algorithmmirror.experiment.SharedProblem
import com.algorithmmirror.experiment.acceptsProblemMimeType
import com.algorithmmirror.experiment.sharedProblem

class ShareProblemActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, ProblemDraftActivity::class.java).apply {
            when (val incoming = readShare(intent)) {
                is SharedProblem.Preview -> putExtra(ProblemDraftActivity.PREVIEW, incoming.text)
                is SharedProblem.Rejected -> putExtra(ProblemDraftActivity.SHARE_ERROR, incoming.error.name)
            }
        })
        finish()
    }

    private fun readShare(intent: Intent): SharedProblem {
        if (intent.action != Intent.ACTION_SEND || !acceptsProblemMimeType(intent.type)) {
            return SharedProblem.Rejected(ProblemInputError.UNSUPPORTED)
        }
        return try {
            val clip = intent.clipData
            val item = clip?.takeIf { it.itemCount == 1 }?.getItemAt(0)
            sharedProblem(intent.type, intent.getCharSequenceExtra(Intent.EXTRA_TEXT), item?.text,
                item?.uri?.toString(), clip?.itemCount ?: 0)
        } catch (_: BadParcelableException) {
            SharedProblem.Rejected(ProblemInputError.UNSUPPORTED)
        } catch (_: ClassCastException) {
            SharedProblem.Rejected(ProblemInputError.UNSUPPORTED)
        }
    }
}
