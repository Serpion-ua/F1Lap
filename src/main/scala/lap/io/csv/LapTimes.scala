package lap.io.csv

import cats.data.OptionT
import cats.effect.Sync
import cats.syntax.all._
import fs2.data.csv.Row
import fs2.io.file.{Files, Path}
import lap.domain.DriverLaps
import lap.io.csv.CsvHelper._
import org.typelevel.log4cats.Logger

import scala.annotation.tailrec
import scala.collection.immutable.VectorBuilder

class LapTimes[F[_]: Files: Sync: Logger](path: Option[Path], chunkSize: Int)
    extends CsvLineParser[F, DriverLaps](path, chunkSize) {

  override def parseLine(row: Row): F[Option[DriverLaps]] = {
    //We assume that data will be processed until malformed lap,
    //i.e. if lap(i) is malformed then only laps(0 until i) will be parsed
    {
      for {
        driverId <- OptionT.fromOption[F](parseDriverId(row.values.head))
        laps <- OptionT.liftF(parseLaps(driverId, row.values.tail, row.line))
      } yield DriverLaps(driverId, laps)
    }.value
  }

  private def parseLaps(driverId: String, cells: List[String], line: Option[Long]): F[Vector[Double]] = {
    @tailrec
    def loop(remaining: List[String], idx: Int, acc: VectorBuilder[Double]): (Vector[Double], Option[(Int, String)]) =
      remaining match {
        case Nil => (acc.result(), None)
        case h :: t =>
          parseTime(h) match {
            case Some(v) => loop(t, idx + 1, acc.addOne(v))
            case None    => (acc.result(), Some((idx, h)))
          }
      }

    val (laps, bad) = loop(cells, 1, new VectorBuilder[Double]())
    bad match {
      case None => laps.pure[F]
      case Some((idx, value)) =>
        val formatedValue = if (value.isBlank) "<BLANK STRING>" else value
        Logger[F]
          .warn(s"Line ${line.getOrElse(-1)}: malformed lap time for driver $driverId at column $idx: $formatedValue") >>
          laps.pure[F]
    }
  }
}
