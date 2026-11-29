package com.kubrobe.orbi.ui.components

import androidx.annotation.StringRes
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.ai.AiProblem

/** A short, plain explanation for each way an AI call can fail. */
@StringRes
fun aiProblemRes(problem: AiProblem): Int = when (problem) {
    AiProblem.NOT_SET_UP -> R.string.ai_problem_not_set_up
    AiProblem.NO_CONNECTION -> R.string.ai_problem_no_connection
    AiProblem.WRONG_TOKEN -> R.string.ai_problem_wrong_token
    AiProblem.BUSY -> R.string.ai_problem_busy
    AiProblem.FAILED -> R.string.ai_problem_failed
}
