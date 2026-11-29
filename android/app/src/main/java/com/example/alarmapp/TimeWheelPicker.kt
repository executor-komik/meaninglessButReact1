package com.example.alarmapp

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
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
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
    val itemCount = range.count()
    val selectedValue = value.coerceIn(range.first, range.last)
    val selectedOffset = selectedValue - range.first
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialWheelIndex(selectedOffset, itemCount),
    )
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(listState, range) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { item ->
                abs(item.offset + item.size / 2 - center)
            }?.index
        }.distinctUntilChanged().collect { centeredIndex ->
            centeredIndex?.let {
                onValueChange(range.first + (it % itemCount))
            }
        }
    }

    LaunchedEffect(selectedOffset, itemCount) {
        if (!listState.isScrollInProgress) {
            val layout = listState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            val centeredIndex = layout.visibleItemsInfo.minByOrNull { item ->
                abs(item.offset + item.size / 2 - center)
            }?.index
            val currentIndex = centeredIndex ?: listState.firstVisibleItemIndex
            val targetIndex = nearestWheelIndex(currentIndex, selectedOffset, itemCount)
            if (centeredIndex != targetIndex) {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    Box(
        modifier = modifier.height(WHEEL_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ITEM_HEIGHT)
                .background(ZalarmBlue),
        )
        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = WHEEL_VERTICAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(count = Int.MAX_VALUE, key = { it }) { index ->
                val itemValue = range.first + (index % itemCount)
                val isSelected = itemValue == selectedValue
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WHEEL_ITEM_HEIGHT)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                        ) {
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

private fun initialWheelIndex(selectedOffset: Int, itemCount: Int): Int {
    val middleIndex = Int.MAX_VALUE / 2
    val alignedMiddleIndex = middleIndex - middleIndex % itemCount
    return alignedMiddleIndex + selectedOffset
}

private fun nearestWheelIndex(currentIndex: Int, targetOffset: Int, itemCount: Int): Int {
    val currentOffset = currentIndex % itemCount
    val forwardDistance = (targetOffset - currentOffset + itemCount) % itemCount
    val backwardDistance = forwardDistance - itemCount
    val distance = if (abs(forwardDistance) <= abs(backwardDistance)) {
        forwardDistance
    } else {
        backwardDistance
    }
    return (currentIndex.toLong() + distance)
        .coerceIn(itemCount.toLong(), (Int.MAX_VALUE - itemCount).toLong())
        .toInt()
}
