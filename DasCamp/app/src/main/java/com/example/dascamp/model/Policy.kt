// Purpose: Holds the policy and guideline text displayed in the app.
// Known outstanding issues: The current text is starter guidance, not the approved final policy.
package com.example.dascamp.model

/**
 * Holds the app's policy text, to be displayed to users (e.g. on a policies screen).
 *
 * Implemented as a singleton `object`, so the text is accessed directly as [Policy.TEXT].
 * Outstanding issue: replace the starter guidelines with the approved app policy.
 */
object Policy {
    /**
     * The policy text shown to users.
     *
     * Currently, a placeholder; the real policies still need to be written.
     */
    const val TEXT = "DasCamp guidelines: treat hosts and guests respectfully, " +
                "follow each campsite's rules, cancel with notice, and do not misuse lotteries."
}
