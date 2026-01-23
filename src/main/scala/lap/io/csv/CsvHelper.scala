package lap.io.csv

import cats.syntax.all._
import lap.domain.{DriverId, LapId, Time}

object CsvHelper {

  def parseLapId(s: String): Option[LapId] = parseInt(s).filter(_ > 0) //rules for filtering shall be on domain level
  def parseTime(s: String): Option[Time] = parseDouble(s).filter(n => n > 0.0 && n.isFinite) //rules for filtering shall be on domain level
  def parseDriverId(s: String): Option[DriverId] = s.trim.some.filter(_.nonEmpty) //rules for filtering shall be on domain level

  private def parseInt(s: String): Option[Int] = s.trim.toIntOption
  private def parseDouble(s: String): Option[Double] = s.trim.toDoubleOption
}
