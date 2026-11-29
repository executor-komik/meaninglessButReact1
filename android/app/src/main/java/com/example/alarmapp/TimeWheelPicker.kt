package com.example.alarmapp

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import java.util.Locale

@Composable
fun TimeWheelPicker(
    value: Int,
    range: IntRange,
    label: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = (value - range.first).coerceIn(0, range.count() - 1)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(listState, range) {
        snapshotFlow { listState.isScrollInProgress }.collect { isScrolling ->
            if (!isScrolling) {
                delay(80)
                if (!listState.isScrollInProgress) {
                    val layout = listState.layoutInfo
                    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
                    val centeredItem = layout.visibleItemsInfo.minByOrNull { item ->
                        abs(item.offset + item.size / 2 - center)
                    }
                    centeredItem?.let { onValueChange(range.first + it.index) }
                }
            }
        }
    }

    LaunchedEffect(selectedIndex) {
        val layout = listState.layoutInfo
        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
        val centeredIndex = layout.visibleItemsInfo.minByOrNull { item ->
            abs(item.offset + item.size / 2 - center)
        }?.index
        if (centeredIndex != selectedIndex) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    Box(
        modifier = modifier
            .height(WHEEL_HEIGHT)
            .clip(RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ITEM_HEIGHT)
                .background(ZalarmPaper, RoundedCornerShape(4.dp))
                .border(2.dp, ZalarmInk, RoundedCornerShape(4.dp)),
        )
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = WHEEL_VERTICAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(count = range.count(), key = { it }) { index ->
                val itemValue = range.first + index
                val isSelected = itemValue == value
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WHEEL_ITEM_HEIGHT)
                        .clickable {
                            onValueChange(itemValue)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = String.format(Locale.ROOT, "%02d", itemValue),
                        color = ZalarmInk.copy(alpha = if (isSelected) 1f else 0.45f),
                        fontSize = if (isSelected) 32.sp else 24.sp,
                        fontWeight = if (isSelected) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Normal
                        },
                        modifier = Modifier.semantics {
                            contentDescription = "$label ${
                                String.format(Locale.ROOT, "%02d", itemValue)
                            }"
                        },
                    )
                }
            }
        }
    }
}

private val WHEEL_HEIGHT = 192.dp
private val WHEEL_ITEM_HEIGHT = 48.dp
private val WHEEL_VERTICAL_PADDING = 72.dp
