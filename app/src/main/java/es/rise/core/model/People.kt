package es.rise.core.model

/** Alguien con quien se hace un plan: una persona o un grupo («Los del cole»). */
data class Person(val name: String, val group: Boolean = false)

/**
 * «Con quién» son etiquetas: se guardan en [Plan.withWhom], una por línea, y los grupos con
 * [GROUP] delante. Lo escrito antes a mano («Ana y Pedro», «con Marta») se parte en etiquetas.
 */
object People {
    const val GROUP = "#"

    fun parse(text: String): List<Person> {
        val value = text.trim()
        if (value.isEmpty()) return emptyList()
        val parts = if ('\n' in value || value.startsWith(GROUP)) {
            value.lines()
        } else {
            value.replaceFirst(Regex("^con\\s+", RegexOption.IGNORE_CASE), "").split(Regex(",|\\s+y\\s+|\\s+e\\s+"))
        }
        return parts.mapNotNull { line ->
            val clean = line.trim()
            val group = clean.startsWith(GROUP)
            val name = clean.removePrefix(GROUP).trim()
            if (name.isEmpty()) null else Person(name, group)
        }.distinctBy { it.name.lowercase() }
    }

    fun format(people: List<Person>): String =
        people.filter { it.name.isNotBlank() }.distinctBy { it.name.trim().lowercase() }
            .joinToString("\n") { (if (it.group) GROUP else "") + it.name.trim() }

    /** «Ana, Pedro y Los del cole», para donde solo cabe texto (calendario, historias). */
    fun joined(people: List<Person>): String? {
        val names = people.map { it.name }
        return when (names.size) {
            0 -> null
            1 -> names[0]
            else -> names.dropLast(1).joinToString(", ") + " y " + names.last()
        }
    }

    /** Las etiquetas que ya se han usado, de la más usada a la menos (para elegirlas sin escribir). */
    fun known(plans: List<Plan>): List<Person> =
        plans.flatMap { it.people }
            .groupBy { it.name.lowercase() }
            .values.sortedByDescending { it.size }
            .map { it.first() }
}

val Plan.people: List<Person> get() = People.parse(withWhom)
