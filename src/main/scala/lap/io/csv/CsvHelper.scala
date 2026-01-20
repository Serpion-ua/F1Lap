package lap.io.csv

import cats.syntax.all._
import lap.domain.{DriverId, LapId, Time}

import scala.util.Try

object CsvHelper {

  def parseLapId(s: String): Option[LapId] = parseInt(s).filter(_ > 0) //rules for filtering shall be on domain level
  def parseTime(s: String): Option[Time] = parseDouble(s).filter(_ > 0.0) //rules for filtering shall be on domain level
  def parseDriverId(s: String): Option[DriverId] = s.trim.some.filter(_.nonEmpty) //rules for filtering shall be on domain level

  private def parseInt(s: String): Option[Int] = Try(s.toInt).toOption
  private def parseDouble(s: String): Option[Double] = Try(s.toDouble).toOption
}
