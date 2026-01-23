package lap.io.csv

import cats.effect.IO
import cats.syntax.all._
import lap.domain.DriverId
import munit.CatsEffectSuite
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger


class LapTimesSuite extends CatsEffectSuite {
  implicit val logger: Logger[IO] = Slf4jLogger.getLoggerFromName[IO]("LapTimesSuite")

  test("LapTimes reads valid CSV into DriverLaps") {
    val p = resourcePath("lap_times_good.csv")
    val reader = new LapTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.map(_.driver), List("ALB", "VER", """R
EV""")) //including driver with new line symbol in name

      val alb = rows.head
      assertEquals(alb.lapsSec.length, 3)
      assertEqualsDouble(alb.lapsSec.head, 112.18, 1e-9)
      assertEqualsDouble(alb.lapsSec.last, 136.656, 1e-9)

      val ver = rows(1)
      assertEquals(ver.lapsSec.length, 3)
      assertEqualsDouble(ver.lapsSec.head, 90.047, 1e-9)
      assertEqualsDouble(ver.lapsSec.last, 90.452, 1e-9)
    }
  }

  test("LapTimes tolerates partially malformed lap time cells by stopping at first bad lap") {
    val p = resourcePath("lap_times_malformed_partial.csv")
    val reader = new LapTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.map(_.driver), List("ALB", "VER", "TER", "RET", "KLO"))

      val alb = rows.head
      assertEquals(alb.lapsSec, Vector(112.18, 138.765))

      val ver = rows(1)
      assertEquals(ver.lapsSec, Vector(90.047, 90.12, 90.452))

      val ter = rows(2)
      assertEquals(ter.lapsSec, Vector(1.0))

      val ret = rows(3)
      assertEquals(ret.lapsSec, Vector(2.0))

      val klo = rows(4)
      assertEquals(klo.lapsSec, Vector())
    }
  }

  test("LapTimes skips a row if driver id is malformed") {
    val p = resourcePath("lap_times_malformed_driver.csv")
    val reader = new LapTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.map(_.driver), List("ALB"))
      assertEquals(rows.head.lapsSec, Vector(112.18, 138.765, 136.656))
    }
  }

  test("LapTimes returns empty drivers stream if csv file is empty") {
    val p = resourcePath("lap_times_empty.csv")
    val reader = new LapTimes[IO](p.some, 64 * 1024)

    reader.readFileToStream().compile.toList.map { rows =>
      assertEquals(rows.map(_.driver), List.empty[DriverId])
    }
  }
}
