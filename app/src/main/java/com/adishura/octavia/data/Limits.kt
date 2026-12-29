package com.adishura.octavia.data

/** Text length limits, kept in one place so every screen uses the same values. */

/** Longest release notes accepted. */
const val MAX_NOTES = 125_000

/** Longest tag or branch name typed into the release form. */
const val MAX_REF = 100

/** Longest release title typed into the release form. */
const val MAX_TITLE = 200

/** Longest title taken from the first "# heading" of imported notes. */
const val MAX_IMPORTED_TITLE = 120

/** Longest search query. */
const val MAX_QUERY = 256

/** Longest repository name (GitHub allows 100 characters). */
const val MAX_REPO_NAME = 100

/** Longest commit message for uploads. */
const val MAX_COMMIT_MESSAGE = 200

/** Longest repository description, website and topics text typed in. */
const val MAX_DESCRIPTION = 350
const val MAX_WEBSITE = 255
const val MAX_TOPICS_TEXT = 1200
