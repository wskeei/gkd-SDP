package io.github.wskeei.swipegap.data

import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.util.FILE_SHORT_URL

@Serializable
data class GithubPoliciesAsset(
    val id: Int,
    val href: String,
) {
    val shortHref: String
        get() = FILE_SHORT_URL + id
}
