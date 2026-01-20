package lap.workflow

import java.util.Locale

package object output {
  def formatDouble(d: Double): String = String.format(Locale.US, "%.3f", d)

  val nl: String = System.lineSeparator()

  def csvEscape(s: String): String = {
    val needsQuotes = s.exists(ch => ch == ',' || ch == '"' || ch == '\n' || ch == '\r')
    if (!needsQuotes) s
    else "\"" + s.replace("\"", "\"\"") + "\""
  }
}
