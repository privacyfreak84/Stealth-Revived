package com.cosmos.unreddit.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.cosmos.unreddit.R
import com.cosmos.unreddit.data.model.User
import com.cosmos.unreddit.data.model.db.SubredditEntity
import com.cosmos.unreddit.ui.common.compose.NsfwTag
import com.cosmos.unreddit.ui.common.compose.rememberPostItems
import com.cosmos.unreddit.ui.common.compose.rememberPersistentLazyListState
import com.cosmos.unreddit.ui.common.compose.BackButton
import com.cosmos.unreddit.ui.common.compose.EmptyState
import com.cosmos.unreddit.ui.common.compose.ErrorState
import com.cosmos.unreddit.ui.common.compose.LoadingRow
import com.cosmos.unreddit.ui.common.compose.LocalLinkActions
import com.cosmos.unreddit.ui.common.compose.PostFeed
import com.cosmos.unreddit.ui.common.compose.ShapedAvatar
import com.cosmos.unreddit.ui.common.compose.SortContext
import com.cosmos.unreddit.ui.common.compose.SortSheet
import com.cosmos.unreddit.ui.common.compose.listPadding
import com.cosmos.unreddit.ui.postlist.DefaultContentPreferences
import com.cosmos.unreddit.ui.navigation.RedditLinkRouter
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.Box
import com.cosmos.unreddit.ui.common.compose.LocalShowNsfw
import com.cosmos.unreddit.ui.common.compose.NsfwFilter
import com.cosmos.unreddit.ui.common.compose.NsfwFilterSheet
import com.cosmos.unreddit.ui.common.compose.rememberNsfwFilter

/** Pill-shaped search field used by the search screens. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Focus only on first open, not every time the user comes back from a post.
    var focusedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoFocus) {
        if (autoFocus && !focusedOnce) {
            focusedOnce = true
            focus.requestFocus()
        }
    }
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconButton(onClick = { onValueChange("") }) { Icon(Icons.Rounded.Clear, null) } }
        } else null,
        singleLine = true,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); onSearch() }),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier.focusRequester(focus),
    )
}

private enum class SearchTab(val label: Int) {
    POSTS(R.string.tab_search_post), SUBREDDITS(R.string.tab_search_subreddit), USERS(R.string.tab_search_user)
}

@Composable
fun SearchScreen(initialQuery: String, onBack: () -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val links = LocalLinkActions.current
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    val query by viewModel.query.collectAsStateWithLifecycle()
    val sorting by viewModel.sorting.collectAsStateWithLifecycle()
    val preferences by viewModel.contentPreferences.collectAsStateWithLifecycle(DefaultContentPreferences)
    var tab by rememberSaveable { mutableStateOf(SearchTab.POSTS) }
    var showSort by rememberSaveable { mutableStateOf(false) }
    var showFilter by rememberSaveable { mutableStateOf(false) }
    val showNsfw = LocalShowNsfw.current
    var nsfwFilterChoice by rememberNsfwFilter()
    val nsfwFilter = if (showNsfw) nsfwFilterChoice else NsfwFilter.ALL

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank() && viewModel.query.value.isBlank()) viewModel.setQuery(initialQuery)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column(Modifier.statusBarsPadding().padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                    BackButton(onBack)
                    SearchField(
                        value = text,
                        onValueChange = { text = it },
                        onSearch = {
                            val input = text.trim()
                            if (input.isNotBlank()) {
                                val postRoute = RedditLinkRouter.extractRedditLink(input)
                                    ?.let(RedditLinkRouter::postRoute)
                                if (postRoute != null) links.navigate(postRoute)
                                else viewModel.setQuery(input)
                            }
                        },
                        placeholder = stringResource(R.string.search_hint),
                        autoFocus = initialQuery.isBlank(),
                        modifier = Modifier.weight(1f),
                    )
                    if (tab == SearchTab.POSTS) {
                        IconButton(onClick = { showSort = true }, shapes = IconButtonDefaults.shapes()) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.sort_title))
                        }
                    } else if (showNsfw) {
                        // Communities and people have no sort; the NSFW filter gets its own button.
                        val active = nsfwFilter != NsfwFilter.ALL
                        IconButton(onClick = { showFilter = true }, shapes = IconButtonDefaults.shapes()) {
                            BadgedBox(badge = { if (active) Badge() }) {
                                Icon(Icons.Rounded.FilterList, stringResource(R.string.nsfw_filter_title))
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val tabs = SearchTab.entries
                    tabs.forEachIndexed { index, item ->
                        ToggleButton(
                            checked = tab == item,
                            onCheckedChange = { tab = item },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(stringResource(item.label), maxLines = 1) }
                    }
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()
        if (query.isBlank()) {
            EmptyState(modifier.padding(top = 64.dp), message = stringResource(R.string.search_empty_hint), icon = Icons.Rounded.Search)
            return@Scaffold
        }
        when (tab) {
            SearchTab.POSTS -> PostFeed(
                posts = rememberPostItems(viewModel.postDataFlow),
                preferences = preferences,
                viewModel = viewModel,
                modifier = modifier,
                nsfwFilter = nsfwFilter,
                scrollKey = "search:posts:$query",
            )
            SearchTab.SUBREDDITS -> {
                val items = viewModel.subredditDataFlow.collectAsLazyPagingItems()
                PagedList(items, modifier, nsfwFilter, scrollKey = "search:subreddits:$query", isNsfw = { it.over18 }) { position, count, subreddit ->
                    SubredditRow(subreddit, position, count)
                }
            }
            SearchTab.USERS -> {
                val items = viewModel.userDataFlow.collectAsLazyPagingItems()
                PagedList(items, modifier, nsfwFilter, scrollKey = "search:users:$query", isNsfw = { it.over18 }) { position, count, user ->
                    UserRow(user, position, count)
                }
            }
        }
    }

    if (showSort) SortSheet(
        sorting, SortContext.SEARCH, onDismiss = { showSort = false }, onSort = viewModel::setSorting,
        nsfwFilter = nsfwFilter.takeIf { showNsfw }, onNsfwFilter = { nsfwFilterChoice = it },
    )
    if (showFilter) NsfwFilterSheet(nsfwFilter, onDismiss = { showFilter = false }, onSelect = { nsfwFilterChoice = it })
}

@Composable
private fun <T : Any> PagedList(
    items: LazyPagingItems<T>,
    modifier: Modifier,
    filter: NsfwFilter,
    scrollKey: String,
    isNsfw: (T) -> Boolean,
    row: @Composable (position: Int, count: Int, item: T) -> Unit,
) {
    // Rows hidden by the filter stay in the list as empty items so Paging keeps loading;
    // shown rows get their segmented-list position among the shown rows only.
    val shown by remember(items, filter) {
        derivedStateOf {
            var next = 0
            val snapshot = items.itemSnapshotList
            IntArray(snapshot.size) { index ->
                val item = snapshot[index]
                if (item != null && filter.allows(isNsfw(item))) next++ else -1
            } to next
        }
    }
    val listState = rememberPersistentLazyListState(scrollKey)
    LazyColumn(state = listState, modifier = modifier, contentPadding = listPadding()) {
        when (val refresh = items.loadState.refresh) {
            is LoadState.Loading -> item { LoadingRow(Modifier.padding(top = 64.dp)) }
            is LoadState.Error -> item {
                ErrorState(message = refresh.error.message ?: stringResource(R.string.network_retry_message), onRetry = items::retry)
            }
            is LoadState.NotLoading -> if (items.itemCount == 0) item { EmptyState() }
        }
        items(items.itemCount) { index ->
            items[index]?.let { item ->
                val (positions, count) = shown
                val position = positions.getOrElse(index) { -1 }
                if (position >= 0) {
                    Box(Modifier.padding(bottom = ListItemDefaults.SegmentedGap)) { row(position, count, item) }
                }
            }
        }
        if (filter != NsfwFilter.ALL && items.itemCount > 0 && shown.second == 0 &&
            items.loadState.append.endOfPaginationReached
        ) {
            item { EmptyState(message = stringResource(R.string.nsfw_filter_empty)) }
        }
        if (items.loadState.append is LoadState.Loading) item { LoadingRow() }
    }
}

@Composable
fun SubredditRow(subreddit: SubredditEntity, index: Int, count: Int) {
    val links = LocalLinkActions.current
    SegmentedListItem(
        onClick = { links.openSubreddit(subreddit.displayName) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = { ShapedAvatar(subreddit.displayName, subreddit.icon) },
        trailingContent = if (subreddit.over18) ({ NsfwTag() }) else null,
        supportingContent = {
            Text(
                listOf(subreddit.getSubscribersCount(), subreddit.title).filter { it.isNotBlank() }.joinToString(" · "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) { Text("r/${subreddit.displayName}", style = MaterialTheme.typography.titleMedium) }
}

@Composable
fun UserRow(user: User, index: Int, count: Int) {
    val links = LocalLinkActions.current
    SegmentedListItem(
        onClick = { links.openUser(user.displayName) },
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = { ShapedAvatar(user.displayName, user.icon) },
        trailingContent = if (user.over18) ({ NsfwTag() }) else null,
        supportingContent = {
            Text(stringResource(R.string.user_karma, user.getPostKarmaCount()), maxLines = 1)
        },
    ) { Text("u/${user.displayName}", style = MaterialTheme.typography.titleMedium) }
}
