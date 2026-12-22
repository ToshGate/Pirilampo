package pt.pirilampo.app.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import pt.pirilampo.app.data.Money

/** Field value with the cursor at the end, so new digits always enter from the right. */
fun amountField(text: String): TextFieldValue = TextFieldValue(text, TextRange(text.length))

/** Applies the automatic comma to whatever the keyboard produced. */
fun autoCommaField(typed: TextFieldValue): TextFieldValue = amountField(Money.autoComma(typed.text))
