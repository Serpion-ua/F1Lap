package lap.workflow.metrics

import cats.effect.IO
import cats.syntax.all._
import fs2.Stream
import lap.domain.{DriverId, DriverLaps, PitStop}
import lap.metrics.{DriverMetrics, MetricsCalculator}
import munit.CatsEffectSuite
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

final class MetricsCalculationPipeSuite extends CatsEffectSuite {
  implicit val logger: Logger[IO] = Slf4jLogger.getLoggerFromName[IO]("MetricsCalculationPipeSuite")

  test("MetricsCalculationPipe emits metrics on LapsMsg and accumulates pit state before calculate") {
    val driver: DriverId = "ALB"

    val pit1 = PitStop(driver = driver, lapId = 5, pitSeconds = 2.5)
    val pit2 = PitStop(driver = driver, lapId = 12, pitSeconds = 2.0)

    val laps = DriverLaps(driver = driver, lapsSec = Vector(100.0, 101.0, 102.0))

    val expected: DriverMetrics =
      DriverMetrics(
        driver = driver,
        avgLapTime = 0.0.some,
        fastestLapTime = 0.0.some,
        avgPitstopTime = None,
        fastestPitstopTime = None,
        avgPitstopLoss = None,
        smallestPitstopLoss = None
      )

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        assertEquals(driverId, driver)

        assert(st.pitLaps.contains(5), "expected pit lap 5 in pitLaps")
        assert(st.pitLaps.contains(12), "expected pit lap 12 in pitLaps")

        assertEquals(st.pitAgg.getMin.getOrElse(-1.0), 2.0)
        assertEqualsDouble(st.pitAgg.getAvg.getOrElse(-1.0), 2.25, 1e-9)

        assertEquals(st.driverLaps, Some(laps))

        expected
      }
    }

    val in: Stream[IO, DriverMessage] =
      Stream(
        PitMsg(pit1),
        PitMsg(pit2),
        LapsMsg(laps)
      )

    in.through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map(out => assertEquals(out, List(expected)))
  }

  test("MetricsCalculationPipe emits metrics on LapsMsg even if no PitMsg were seen") {
    val driver: DriverId = "NOR"
    val laps = DriverLaps(driver = driver, lapsSec = Vector(90.0, 91.0))

    val expected: DriverMetrics =
      DriverMetrics(
        driver = driver,
        avgLapTime = 1.0.some,
        fastestLapTime = 1.0.some,
        avgPitstopTime = None,
        fastestPitstopTime = None,
        avgPitstopLoss = None,
        smallestPitstopLoss = None
      )

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        assertEquals(driverId, driver)
        assertEquals(st.pitAgg.getAvg, None)
        assertEquals(st.pitAgg.getMin, None)
        assert(st.pitLaps.isEmpty, "expected pitLaps empty")
        assertEquals(st.driverLaps, Some(laps))
        expected
      }
    }

    Stream(LapsMsg(laps))
      .through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map(out => assertEquals(out, List(expected)))
  }

  test("MetricsCalculationPipe isolates state per driver with interleaved messages") {
    val d1: DriverId = "VER"
    val d2: DriverId = "HAM"

    val pit1 = PitStop(driver = d1, lapId = 2, pitSeconds = 2.4)
    val pit2 = PitStop(driver = d2, lapId = 5, pitSeconds = 2.1)

    val laps1 = DriverLaps(driver = d1, lapsSec = Vector(100.0))
    val laps2 = DriverLaps(driver = d2, lapsSec = Vector(110.0))

    val m1 = DriverMetrics(d1, 1.0.some, 1.0.some, None, None, None, None)
    val m2 = DriverMetrics(d2, 2.0.some, 2.0.some, None, None, None, None)

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        driverId match {
          case `d1` =>
            assert(st.pitLaps.contains(2), "d1 should have pit lap 2")
            assertEquals(st.pitAgg.getMin, Some(2.4))
            assertEquals(st.driverLaps, Some(laps1))
            m1
          case `d2` =>
            assert(st.pitLaps.contains(5), "d2 should have pit lap 5")
            assertEquals(st.pitAgg.getMin, Some(2.1))
            assertEquals(st.driverLaps, Some(laps2))
            m2
          case other =>
            fail(s"Unexpected driverId: $other")
        }
      }
    }

    val in =
      Stream[IO, DriverMessage](
        PitMsg(pit1),
        PitMsg(pit2),
        LapsMsg(laps2), // emit for d2 first
        LapsMsg(laps1)  // emit for d1 later
      )

    in.through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map { out =>
        // output order should follow arrival of LapsMsg
        assertEquals(out, List(m2, m1))
      }
  }

  test("MetricsCalculationPipe keeps only the first pit stop time for duplicate lap ids") {
    val driver: DriverId = "DUP"

    val pitFirst = PitStop(driver = driver, lapId = 3, pitSeconds = 5.0)
    val pitDup = PitStop(driver = driver, lapId = 3, pitSeconds = 2.0)

    val laps = DriverLaps(driver, Vector(100.0, 101.0, 102.0))

    val expected = DriverMetrics(driver, 0.0.some, 0.0.some, None, None, None, None)

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        assertEquals(driverId, driver)
        assertEquals(st.pitLaps.size, 1)
        assert(st.pitLaps.contains(3), "expected pit lap 3 in pitLaps")
        assertEquals(st.pitAgg.getMin, Some(5.0))
        assertEquals(st.pitAgg.getAvg, Some(5.0))
        expected
      }
    }

    Stream[IO, DriverMessage](
      PitMsg(pitFirst),
      PitMsg(pitDup),
      LapsMsg(laps)
    ).through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map(out => assertEquals(out, List(expected)))
  }

  test("MetricsCalculationPipe emits metrics for each LapsMsg; second LapsMsg creates new state") {
    val driver: DriverId = "LEC"
    val laps1 = DriverLaps(driver, Vector(1.0))
    val laps2 = DriverLaps(driver, Vector(2.0))

    val m1 = DriverMetrics(driver, 1.0.some, 1.0.some, None, None, None, None)
    val m2 = DriverMetrics(driver, 2.0.some, 2.0.some, None, None, None, None)

    var calls = 0

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        calls += 1
        calls match {
          case 1 =>
            assertEquals(st.driverLaps, Some(laps1))
            assert(st.pitLaps.isEmpty)
            m1
          case 2 =>
            assertEquals(st.driverLaps, Some(laps2))
            assert(st.pitLaps.isEmpty)
            m2
          case n =>
            fail(s"Unexpected calculate call count: $n")
        }
      }
    }

    Stream[IO, DriverMessage](LapsMsg(laps1), LapsMsg(laps2))
      .through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map(out => assertEquals(out, List(m1, m2)))
  }

  test("PitMsg after LapsMsg emits separate pit-only metrics after stream ends") {
    val driver: DriverId = "SAI"
    val laps = DriverLaps(driver, Vector(100.0, 101.0))

    val pitLate = PitStop(driver = driver, lapId = 2, pitSeconds = 2.0)

    val mLaps = DriverMetrics(driver, 0.0.some, 0.0.some, None, None, None, None)
    val mPits = DriverMetrics(driver, None, None, 2.0.some, 2.0.some, None, None)

    var calls = 0

    val calc = new MetricsCalculator {
      override def calculate(driverId: DriverId, st: DriverState): DriverMetrics = {
        calls += 1
        calls match {
          case 1 =>
            assertEquals(driverId, driver)
            assert(st.pitLaps.isEmpty, "late pit should NOT be visible during lap calculation")
            assertEquals(st.pitAgg.getAvg, None)
            assertEquals(st.driverLaps, Some(laps))
            mLaps
          case 2 =>
            assertEquals(driverId, driver)
            assertEquals(st.driverLaps, None)
            assertEquals(st.pitLaps.size, 1)
            assert(st.pitLaps.contains(2), "expected pit lap 2 in pitLaps")
            assertEquals(st.pitAgg.getAvg, Some(2.0))
            assertEquals(st.pitAgg.getMin, Some(2.0))
            mPits
          case n =>
            fail(s"Unexpected calculate call count: $n")
        }
      }
    }

    val in = Stream[IO, DriverMessage](
      LapsMsg(laps),
      PitMsg(pitLate)
    )

    in.through(MetricsCalculationPipe.pipe[IO](calc))
      .compile
      .toList
      .map { out =>
        assertEquals(out, List(mLaps, mPits))
      }
  }
}
