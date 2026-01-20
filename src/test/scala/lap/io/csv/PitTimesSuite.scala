package lap.io.csv

import cats.effect.IO
import cats.syntax.all._
import munit.CatsEffectSuite
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger


class PitTimesSuite extends CatsEffectSuite {
  implicit val logger: Logger[IO] = Slf4jLogger.getLoggerFromName[IO]("PitTimesSuite")

  test("PitTimes reads valid CSV into PitStop") {
    val p = resourcePath("pit_times_good.csv")
    val reader = new PitTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.length, 3)

      val first = rows.head
      assertEquals(first.driver, "ALB")
      assertEquals(first.lapId, 2)
      assertEqualsDouble(first.pitSeconds, 2.24, 1e-9)

      val last = rows.last
      assertEquals(last.driver, "VER")
      assertEquals(last.lapId, 27)
      assertEqualsDouble(last.pitSeconds, 2.10, 1e-9)
    }
  }

  test("PitTimes skips malformed lines (wrong column count, bad lap, bad time)") {
    val p = resourcePath("pit_times_malformed.csv")
    val reader = new PitTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.map(ps => (ps.lapId, ps.driver, ps.pitSeconds)),
        List(
          (2, "ALB", 2.24),
          (27, "VER", 2.10)
        )
      )
    }
  }
}
