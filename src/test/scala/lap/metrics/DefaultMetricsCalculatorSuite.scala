package lap.metrics

import lap.domain.{DriverId, DriverLaps, Time}
import lap.workflow.metrics.DriverState
import munit.CatsEffectSuite

class DefaultMetricsCalculatorSuite extends CatsEffectSuite {

  private def mkState(
      laps: Option[Vector[Time]],
      pitLaps: Set[Int],
      pitSeconds: List[Time]
  ): DriverState = {
    val st = new DriverState
    pitLaps.foreach(st.pitLaps.add)
    pitSeconds.foreach(st.pitAgg.add)
    st.driverLaps = laps.map(ls => DriverLaps("X", ls))
    st
  }

  private def assertOptClose(actual: Option[Double], expected: Option[Double], eps: Double = 1e-9): Unit =
    (actual, expected) match {
      case (None, None) => ()
      case (Some(a), Some(e)) =>
        assert(math.abs(a - e) <= eps, s"Expected $e but got $a (eps=$eps)")
      case _ =>
        fail(s"Expected $expected but got $actual")
    }

  test("calculate: returns empty lap metrics when driverLaps is None, but keeps pit metrics") {
    val driver: DriverId = "ANT"
    val st = mkState(
      laps = None,
      pitLaps = Set(2, 9, 20),
      pitSeconds = List(2.24, 2.21, 3.13)
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    assertEquals(m.driver, driver)
    assertEquals(m.avgLapTime, None)
    assertEquals(m.fastestLapTime, None)

    assertOptClose(m.avgPitstopTime, Some((2.24 + 2.21 + 3.13) / 3.0))
    assertEquals(m.fastestPitstopTime, Some(2.21))

    assertEquals(m.avgPitstopLoss, None)
    assertEquals(m.smallestPitstopLoss, None)
  }

  test("calculate: computes avg and fastest lap time over all laps") {
    val driver: DriverId = "AAA"
    val laps = Vector(10.0, 20.0, 30.0, 40.0)
    val st = mkState(
      laps = Some(laps),
      pitLaps = Set.empty,
      pitSeconds = Nil
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    assertOptClose(m.avgLapTime, Some(25.0))
    assertEquals(m.fastestLapTime, Some(10.0))

    // no pits => pit metrics None
    assertEquals(m.avgPitstopTime, None)
    assertEquals(m.fastestPitstopTime, None)
    assertEquals(m.avgPitstopLoss, None)
    assertEquals(m.smallestPitstopLoss, None)
  }

  test("calculate: computes avg and fastest pitstop time from pitAgg") {
    val driver: DriverId = "PIT"
    val st = mkState(
      laps = Some(Vector(100.0, 100.0, 100.0)),
      pitLaps = Set(2),
      pitSeconds = List(2.50, 2.10, 3.00)
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    assertOptClose(m.avgPitstopTime, Some((2.50 + 2.10 + 3.00) / 3.0))
    assertEquals(m.fastestPitstopTime, Some(2.10))
  }

  test("calculate: computes pit stop loss") {
    val driver: DriverId = "ANT"
    val laps = Vector(
      111.613, //1
      133.229, //2 pit
      153.55, //3 out
      115.035, //4
      121.805, //5
      135.762, //6
      115.536, //7
      105.576, //8
      99.336, //9 pit
      125.979, //10 out
      108.439, //11
      107.009, //12
      118.898, //13
      136.49, //14
      140.841, //15
      164.171, //16
      169.605, //17
      133.8, //18
      151.136, //19
      154.329, //20 pit
      164.784, //21 out
      115.501, //22
      116.7 //23
    )

    val pitLapSet = Set(2, 9, 20)
    val st = mkState(
      laps = Some(laps),
      pitLaps = pitLapSet,
      pitSeconds = List(2.24, 2.21, 3.13)
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    // Baseline = avg non-pit laps (exclude 2, 9, 20)
    val baseline =
      laps.zipWithIndex.collect { case (t, i) if !pitLapSet.contains(i + 1) => t }.sum /
        (laps.length - pitLapSet.size).toDouble

    // Loss@2 = (lap2-baseline) + (lap3-baseline)
    val loss2 = (laps(1) - baseline) + (laps(2) - baseline)
    val loss9 = (laps(8) - baseline) + (laps(9) - baseline)
    val loss20 = (laps(19) - baseline) + (laps(20) - baseline)

    val avgLoss = (loss2 + loss9 + loss20) / 3.0
    val minLoss = List(loss2, loss9, loss20).min

    assertOptClose(m.avgPitstopLoss, Some(avgLoss))
    assertOptClose(m.smallestPitstopLoss, Some(minLoss))
  }

  test("calculate: ignores pit on last lap for pit-loss") {
    val driver: DriverId = "LAST"
    val laps = Vector(100.0, 110.0, 120.0) // 3 laps
    val st = mkState(
      laps = Some(laps),
      pitLaps = Set(3), // pit on last lap => out lap doesn't exist
      pitSeconds = List(2.0)
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    // baseline exists (non-pit laps are laps 1 and 2), but pit-loss has zero valid pits => None
    assertEquals(m.avgPitstopLoss, None)
    assertEquals(m.smallestPitstopLoss, None)
  }

  test("calculate: pit-loss is None when baseline non-pit cannot be computed (all laps are pit laps)") {
    val driver: DriverId = "ALLPIT"
    val laps = Vector(100.0, 110.0, 120.0)

    val st = mkState(
      laps = Some(laps),
      pitLaps = Set(1, 2, 3), // no non-pit laps => baseline None
      pitSeconds = List(2.0, 2.1, 2.2)
    )

    val m = DefaultMetricsCalculator.calculate(driver, st)

    assertEquals(m.avgPitstopLoss, None)
    assertEquals(m.smallestPitstopLoss, None)
  }
}
