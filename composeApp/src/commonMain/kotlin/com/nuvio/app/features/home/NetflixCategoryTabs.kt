package com.nuvio.app.features.home

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.tvFocusRing
import com.nuvio.app.features.catalog.CatalogTarget

/**
 * Netflix-style top category tabs for filtering Home catalog rows.
 * Kept isolated in its own file so upstream NuvioMobile rebases stay minimal.
 */
enum class NetflixCategoryTab(val label: String) {
    Home("Home"),
    TvShows("TV Shows"),
    Movies("Movies"),
    Anime("Anime"),
    NewAndPopular("New & Popular"),
    MyList("My List"),
    Languages("Languages"),
}

private val NEW_POPULAR_KEYWORDS = listOf(
    "popular",
    "trending",
    "new",
    "top",
    "latest",
    "featured",
    "upcoming",
    "recent",
)

private val ANIME_KEYWORDS = listOf(
    "anime",
    "kitsu",
    "anilist",
    "mal",
    "crunchyroll",
)

private val LANGUAGE_KEYWORDS = listOf(
    "language",
    "hindi",
    "korean",
    "japanese",
    "spanish",
    "french",
    "german",
    "tamil",
    "telugu",
    "malayalam",
    "international",
    "foreign",
)

fun filterCatalogsByNetflixTab(
    definitions: List<HomeCatalogDefinition>,
    tab: NetflixCategoryTab,
): List<HomeCatalogDefinition> = when (tab) {
    NetflixCategoryTab.Home -> definitions
    NetflixCategoryTab.TvShows -> definitions.filter { def ->
        val normalizedType = def.type.lowercase()
        (normalizedType == "series" || normalizedType == "tv" || normalizedType == "show") &&
            !def.isAnimeCatalog()
    }
    NetflixCategoryTab.Movies -> definitions.filter { def ->
        def.type.equals("movie", ignoreCase = true) && !def.isAnimeCatalog()
    }
    NetflixCategoryTab.Anime -> definitions.filter { def -> def.isAnimeCatalog() }
    NetflixCategoryTab.NewAndPopular -> definitions.filter { def -> def.isNewOrPopularCatalog() }
        .ifEmpty { definitions }
    NetflixCategoryTab.MyList -> emptyList()
    NetflixCategoryTab.Languages -> definitions.filter { def -> def.isLanguageCatalog() }
        .ifEmpty { definitions }
}

fun HomeCatalogSection.matchesNetflixTab(tab: NetflixCategoryTab): Boolean = when (tab) {
    NetflixCategoryTab.Home -> true
    NetflixCategoryTab.TvShows -> {
        val normalizedType = target.contentType.lowercase()
        (normalizedType == "series" || normalizedType == "tv" || normalizedType == "show") &&
            !isAnimeSection()
    }
    NetflixCategoryTab.Movies -> target.contentType.equals("movie", ignoreCase = true) && !isAnimeSection()
    NetflixCategoryTab.Anime -> isAnimeSection()
    NetflixCategoryTab.NewAndPopular -> isNewOrPopularSection()
    NetflixCategoryTab.MyList -> target is CatalogTarget.Library
    NetflixCategoryTab.Languages -> isLanguageSection()
}

private fun HomeCatalogSection.isAnimeSection(): Boolean {
    if (target.contentType.equals("anime", ignoreCase = true)) return true
    val addonTarget = target as? CatalogTarget.Addon
    val haystack = buildString {
        append(title).append(' ')
        append(subtitle).append(' ')
        append(addonName).append(' ')
        append(addonTarget?.catalogId.orEmpty()).append(' ')
        append(addonTarget?.genre.orEmpty())
    }.lowercase()
    return ANIME_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

private fun HomeCatalogSection.isLanguageSection(): Boolean {
    val addonTarget = target as? CatalogTarget.Addon
    val haystack = buildString {
        append(title).append(' ')
        append(subtitle).append(' ')
        append(addonName).append(' ')
        append(addonTarget?.catalogId.orEmpty()).append(' ')
        append(addonTarget?.genre.orEmpty())
    }.lowercase()
    return LANGUAGE_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

private fun HomeCatalogDefinition.isAnimeCatalog(): Boolean {
    if (type.equals("anime", ignoreCase = true)) return true
    val haystack = buildString {
        append(catalogName).append(' ')
        append(catalogId).append(' ')
        append(addonName).append(' ')
        append(genre.orEmpty())
    }.lowercase()
    return ANIME_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

private fun HomeCatalogSection.isNewOrPopularSection(): Boolean {
    val addonTarget = target as? CatalogTarget.Addon
    val haystack = buildString {
        append(title).append(' ')
        append(subtitle).append(' ')
        append(addonName).append(' ')
        append(addonTarget?.catalogId.orEmpty()).append(' ')
        append(addonTarget?.genre.orEmpty())
    }.lowercase()
    return NEW_POPULAR_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

private fun HomeCatalogDefinition.isNewOrPopularCatalog(): Boolean {
    val haystack = buildString {
        append(catalogName).append(' ')
        append(catalogId).append(' ')
        append(addonName).append(' ')
        append(genre.orEmpty())
    }.lowercase()
    return NEW_POPULAR_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

private fun HomeCatalogDefinition.isLanguageCatalog(): Boolean {
    val haystack = buildString {
        append(catalogName).append(' ')
        append(catalogId).append(' ')
        append(addonName).append(' ')
        append(genre.orEmpty())
    }.lowercase()
    return LANGUAGE_KEYWORDS.any { keyword -> haystack.contains(keyword) }
}

/**
 * Single unified Netflix-style TV top navigation bar:
 * `[NUVIO]  Home  TV Shows  Movies  Anime  My List  Languages  ...  [Search]  [Profile]`
 * Every interactive item shows a crisp white D-pad focus ring.
 */
@Composable
fun NetflixCategoryTabBar(
    selectedTab: NetflixCategoryTab,
    onTabSelected: (NetflixCategoryTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<NetflixCategoryTab> = NetflixCategoryTab.entries,
    onSearchClick: (() -> Unit)? = null,
    onLibraryClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
    initialFocusRequester: FocusRequester? = null,
    tabFocusRequesters: List<FocusRequester>? = null,
    onDownPressed: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xE0080808),
                        Color(0x99080808),
                        Color.Transparent,
                    ),
                ),
            )
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "NUVIO",
            color = Color(0xFFE50914),
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(end = 14.dp),
        )

        val internalRequesters = remember(tabs.size) { List(tabs.size) { FocusRequester() } }
        val tabRequesters = tabFocusRequesters?.takeIf { it.size == tabs.size } ?: internalRequesters
        val homeTabRequester = if (tabFocusRequesters == null && initialFocusRequester != null) {
            initialFocusRequester
        } else {
            tabRequesters.first()
        }
        val lastTabRequester = tabRequesters.last()
        val searchFocusRequester = remember { FocusRequester() }
        val topBarVerticalKeyNav = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.DirectionUp -> true
                Key.DirectionDown -> {
                    if (onDownPressed != null) {
                        onDownPressed()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { tabIndex, tab ->
                val isFirstTab = tabIndex == 0
                val isLastTab = tabIndex == tabs.lastIndex
                val isSelected = tab == selectedTab
                var isFocused by remember { mutableStateOf(false) }

                val shape = RoundedCornerShape(50)
                val backgroundColor = when {
                    isSelected -> Color.White
                    isFocused -> Color(0x66FFFFFF)
                    else -> Color(0x66141414)
                }
                val contentColor = if (isSelected) Color.Black else Color.White
                val borderStroke = when {
                    isSelected && isFocused -> BorderStroke(2.5.dp, Color(0xFFE50914))
                    isFocused -> BorderStroke(2.5.dp, Color.White)
                    isSelected -> null
                    else -> BorderStroke(1.dp, Color(0x55FFFFFF))
                }

                Surface(
                    modifier = Modifier
                        .clip(shape)
                        .focusRequester(if (isFirstTab) homeTabRequester else tabRequesters[tabIndex])
                        .then(
                            if (isLastTab && onSearchClick != null) {
                                Modifier.onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                                        runCatching { searchFocusRequester.requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                }
                            } else {
                                Modifier
                            },
                        )
                        .then(topBarVerticalKeyNav)
                        .onFocusChanged {
                            val now = it.isFocused || it.hasFocus
                            isFocused = now
                            // Moving onto a category tab activates it immediately (no OK needed).
                            if (now && !isSelected) onTabSelected(tab)
                        }
                        .clickable { onTabSelected(tab) },
                    shape = shape,
                    color = backgroundColor,
                    border = borderStroke,
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            color = contentColor,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (onSearchClick != null || onLibraryClick != null || onProfileClick != null) {
            Spacer(modifier = Modifier.size(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onSearchClick?.let { click ->
                    NetflixTopBarIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "Search",
                        modifier = Modifier
                            .focusRequester(searchFocusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionLeft) {
                                    runCatching { lastTabRequester.requestFocus() }
                                    true
                                } else {
                                    false
                                }
                            }
                            .then(topBarVerticalKeyNav),
                        onClick = click,
                    )
                }
                onLibraryClick?.let { click ->
                    NetflixTopBarIconButton(
                        icon = Icons.Rounded.VideoLibrary,
                        contentDescription = "Library",
                        modifier = topBarVerticalKeyNav,
                        onClick = click,
                    )
                }
                onProfileClick?.let { click ->
                    NetflixTopBarIconButton(
                        icon = Icons.Rounded.Person,
                        contentDescription = "Switch Profile",
                        modifier = topBarVerticalKeyNav,
                        onClick = click,
                    )
                }
            }
        }
    }
}

@Composable
private fun NetflixTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .tvFocusRing(CircleShape, borderWidth = 2.5.dp, focusedScale = 1.08f)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = Color(0x33FFFFFF),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Coordinates single-BACK focus recovery between HomeScreen and MainAppContent's root BackHandler,
 * guaranteeing that BACK never drops focus to blank or opens "Exit app" while focus is in content/blank.
 */
object TvHomeBackGuard {
    internal var onBackAttempt: (() -> Boolean)? = null
    internal var onRestoreFocus: (() -> Unit)? = null

    fun tryConsumeBack(): Boolean = onBackAttempt?.invoke() == true
    fun restoreFocus() {
        onRestoreFocus?.invoke()
    }
}
