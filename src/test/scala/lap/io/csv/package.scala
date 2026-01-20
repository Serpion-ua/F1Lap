package lap.io

import fs2.io.file.Path
import munit.Assertions.fail

import java.nio.file.Paths

package object csv {
  def resourcePath(name: String): Path = {
    val url = Option(getClass.getClassLoader.getResource(name))
      .getOrElse(fail(s"Test resource not found: $name"))
    Path.fromNioPath(Paths.get(url.toURI))
  }
}
