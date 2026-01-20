package lap.io.csv

import cats.effect.Sync
import cats.implicits.catsSyntaxApplicativeId
import fs2.data.csv.Row
import fs2.io.file.{Files, Path}
import lap.domain.DriverLaps
import lap.io.csv.CsvHelper._
import org.typelevel.log4cats.Logger

class LapTimes[F[_]: Files: Sync: Logger](path: Option[Path], chunkSize: Int)
    extends CsvLineParser[F, DriverLaps](path, chunkSize) {

  override def parseLine(row: Row): F[Option[DriverLaps]] = {
    //TODO detect malformed line errors more precisely, and handle them
    //We assume that data will be processed until malformed lap,
    //i.e. if lap(i) is malformed then only laps(0 until i) will be parsed
    {
      for {
        driver <- parseDriverId(row.values.head)
        laps = row.values.tail.map(parseTime).takeWhile(_.isDefined).flatten.toVector
      } yield DriverLaps(driver, laps)
    }.pure[F]
  }
}
