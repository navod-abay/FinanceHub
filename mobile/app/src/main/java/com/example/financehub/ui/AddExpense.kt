package com.example.financehub.ui

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.navigation.NavController
import androidx.compose.ui.unit.dp
import com.example.financehub.ui.components.NavBar
import com.example.financehub.viewmodel.ExpenseViewModel

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization


@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
@Composable
fun AddExpense(navController: NavController, viewModel: ExpenseViewModel) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabTitles = listOf("Add Expense", "Add Target")
    Scaffold (
        bottomBar = { NavBar(navController) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            when (selectedTab) {
                0 -> ExpenseForm(viewModel, navController)
                1 -> TargetForm(viewModel, navController)
            }
        }
    }
}



@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
@Composable
fun ExpenseForm(
    viewModel: ExpenseViewModel,
    navController: NavController
) {
    var showTagDialog by remember { mutableStateOf(false) }
    val newTagText by viewModel.newTagText.collectAsState()

    val newTags  = viewModel.newTags


    val reccommendedTags by viewModel.reccommendedTags.collectAsState()
    val selectedTags by viewModel.selectedTags.collectAsState()

    // Predefined tags (you can modify this list)
    val suggestedTags by viewModel.matchingTags.collectAsState()
    val lastNameFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Name field
        OutlinedTextField(
            value = viewModel.name.value,
            onValueChange = { viewModel.name.value = it },
            label = { Text("Expense Name") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = {

                }
            ),
            singleLine = true,
        )

        // Amount field
        OutlinedTextField(
            value = viewModel.amount.value,
            onValueChange = { viewModel.amount.value = it },
            label = { Text("Amount") },
            modifier = Modifier.fillMaxWidth().focusRequester(lastNameFocusRequester),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    // Clear focus when "Done" is pressed
                    focusManager.clearFocus()
                }
            )
        )

        Row (
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ){
            OutlinedTextField(
                value = viewModel.dayState.value,
                onValueChange = {
                    viewModel.dayState.value = it
                },
                label = { Text("Day") },
                modifier = Modifier.weight(1f).focusRequester(lastNameFocusRequester),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    capitalization = KeyboardCapitalization.Sentences
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        // Clear focus when "Done" is pressed
                        focusManager.clearFocus()
                    }
                )
            )
            OutlinedTextField(
                    value = viewModel.monthState.value,
            onValueChange = {
                viewModel.monthState.value = it

            },
            label = { Text("Month") },
            modifier = Modifier.weight(1f).focusRequester(lastNameFocusRequester),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    // Clear focus when "Done" is pressed
                    focusManager.clearFocus()
                }
            )
            )
            OutlinedTextField(
            value = viewModel.yearState.value,
            onValueChange = {
                viewModel.yearState.value = it
            },
            label = { Text("Amount") },
            modifier = Modifier.weight(1f).focusRequester(lastNameFocusRequester),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    // Clear focus when "Done" is pressed
                    focusManager.clearFocus()
                }
            )
        )
        }

        // Tags section
        Text(
            text = "Tags",
            style = MaterialTheme.typography.titleMedium
        )

        Row (horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(state = rememberScrollState())
        ){
            selectedTags.forEach { tag ->
                InputChip(
                    selected = true,
                    onClick = { },
                    label = { Text(tag.tag) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                viewModel.deselectTag(tag)
                            }
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove tag"
                            )
                        }
                    }
                )
            }
            newTags.forEach { tag ->
                InputChip(
                    selected = true,
                    onClick = { },
                    label = { Text(tag) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                newTags.remove(tag)
                            }
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove tag"
                            )
                        }
                    }
                )
            }
        }
        // Selected tags
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
//            items(selectedTags.toList()) { tag ->
//                InputChip(
//                    selected = true,
//                    onClick = { },
//                    label = { Text(tag.tag) },
//                    trailingIcon = {
//                        IconButton(
//                            onClick = {
//                                viewModel.deselectTag(tag)
//                            }
//                        ) {
//                            Icon(
//                                Icons.Default.Close,
//                                contentDescription = "Remove tag"
//                            )
//                        }
//                    }
//                )
//            }
//            items(newTags) { tag ->
//            }
            items(suggestedTags) { tag ->
                InputChip(
                    selected = false,
                    onClick = { viewModel.clickSuggestedTag(tag)},
                    label = { Text(tag.tag) },
                )
            }
            items(reccommendedTags) { tag ->
                InputChip(
                    selected = false,
                    onClick = { viewModel.clickRecommendedTag(tag)},
                    label = { Text(tag.tag) },
                )
            }

        }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Custom tag input
            OutlinedTextField(
                value = newTagText,
                onValueChange = {
                    viewModel.updateNewTagText(it)
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences, // Capitalize first letter
                    imeAction = ImeAction.Done // Show "Done" on keyboard
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        showTagDialog = false
                    }
                ),
                label = { Text("New Tag") },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    if(newTagText.isNotEmpty()) {
                        IconButton(onClick = {viewModel.onNewTagTextAddition()}) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Add New Tag"
                            )
                        }
                    }
                }
            )

        }

        // Submit button
        Button(
            onClick = {
                        viewModel.addExpense()
                        navController.navigate("home")
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Submit Expense")
        }
    }




}


@Composable
private fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val rows = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
        var currentRow = mutableListOf<androidx.compose.ui.layout.Placeable>()
        var currentRowWidth = 0

        measurables.forEach { measurable ->
            val placeable = measurable.measure(constraints)
            if (currentRowWidth + placeable.width > constraints.maxWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentRowWidth = 0
            }
            currentRow.add(placeable)
            currentRowWidth += placeable.width
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }

        val height = rows.sumOf { row -> row.maxOf { it.height } }

        layout(constraints.maxWidth, height) {
            var y = 0
            rows.forEach { row ->
                var x = 0
                row.forEach { placeable ->
                    placeable.place(x, y)
                    x += placeable.width
                }
                y += row.maxOf { it.height }
            }
        }
    }
}