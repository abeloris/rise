package es.rise.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import es.rise.R
import es.rise.core.designsystem.theme.Accent
import es.rise.core.designsystem.theme.Surface1
import es.rise.core.designsystem.theme.Surface2
import es.rise.core.designsystem.theme.Surface3
import es.rise.core.designsystem.theme.TextFaint
import es.rise.core.designsystem.theme.TextMuted
import es.rise.core.designsystem.theme.TextPrimary
import es.rise.core.model.People
import es.rise.core.model.Person

val Person.icon: ImageVector get() = if (group) Icons.Rounded.Groups else Icons.Rounded.Person

/** Con quién, como etiquetas: una personita por cada uno (o varias, si es un grupo). */
@Composable
fun PeopleChips(people: List<Person>, modifier: Modifier = Modifier, container: Color = Surface2, content: Color = TextPrimary) {
    if (people.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        people.forEach { PersonChip(it, container, content) }
    }
}

@Composable
private fun PersonChip(person: Person, container: Color, content: Color, trailing: (@Composable () -> Unit)? = null, onIcon: (() -> Unit)? = null) {
    Row(
        Modifier.clip(CircleShape).background(container).padding(start = 8.dp, end = if (trailing != null) 2.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            person.icon,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.padding(vertical = 6.dp).size(18.dp).then(if (onIcon != null) Modifier.clickable(onClick = onIcon) else Modifier),
        )
        Spacer(Modifier.width(6.dp))
        Text(person.name, style = MaterialTheme.typography.labelLarge, color = content)
        trailing?.invoke()
    }
}

/**
 * Elegir con quién: las etiquetas puestas (tocar su icono cambia persona ↔ grupo; la × la quita),
 * las ya usadas en otros planes para ponerlas de un toque y un campo para crear una nueva, como
 * persona o como grupo. Devuelve el texto de [Plan.withWhom] ([People.format]).
 */
@Composable
fun PeopleField(value: String, onChange: (String) -> Unit, known: List<Person>, modifier: Modifier = Modifier, container: Color = Surface1) {
    val people = People.parse(value)
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(false) }
    fun set(list: List<Person>) = onChange(People.format(list))
    fun add() {
        val clean = name.trim()
        if (clean.isEmpty()) return
        set(people.filterNot { it.name.equals(clean, ignoreCase = true) } + Person(clean, group))
        name = ""
        group = false
    }
    Column(modifier) {
        Text(
            stringResource(R.string.field_with),
            style = MaterialTheme.typography.labelLarge,
            color = TextMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        if (people.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                people.forEach { p ->
                    PersonChip(
                        p,
                        Surface3,
                        TextPrimary,
                        onIcon = { set(people.map { if (it == p) it.copy(group = !it.group) else it }) },
                        trailing = {
                            IconButton(onClick = { set(people - p) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_remove), tint = TextMuted, modifier = Modifier.size(16.dp))
                            }
                        },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(container), verticalAlignment = Alignment.CenterVertically) {
            // Persona o grupo: el icono de la etiqueta nueva.
            IconButton(onClick = { group = !group }) {
                Icon(if (group) Icons.Rounded.Groups else Icons.Rounded.Person, contentDescription = stringResource(if (group) R.string.people_group else R.string.people_person), tint = Accent)
            }
            TextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(if (group) R.string.people_hint_group else R.string.people_hint), color = TextFaint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            if (name.isNotBlank()) {
                IconButton(onClick = { add() }) { Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add), tint = TextPrimary) }
            }
        }
        Text(
            stringResource(R.string.people_icon_hint),
            style = MaterialTheme.typography.bodySmall,
            color = TextFaint,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
        val chosen = people.map { it.name.lowercase() }.toSet()
        val typed = name.trim().lowercase()
        val suggestions = known.filter { it.name.lowercase() !in chosen && (typed.isEmpty() || it.name.lowercase().contains(typed)) }.take(8)
        if (suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                suggestions.forEach { s ->
                    Row(
                        Modifier.clip(CircleShape).background(Surface2).clickable { set(people + s); name = "" }
                            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Icon(s.icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.name, style = MaterialTheme.typography.labelLarge, color = TextMuted)
                    }
                }
            }
        }
        Spacer(Modifier.height(0.dp))
    }
}
