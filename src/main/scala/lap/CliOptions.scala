package lap

import caseapp._
import caseapp.core.argparser.ArgParser
import fs2.io.file.Path

case class CliOptions(
    @HelpMessage("Path to .csv file with laps data")
    laps: Option[Path] = None,
    @HelpMessage("Optional path to .csv file with pits data")
    pits: Option[Path] = None,
    @HelpMessage("Top N drivers per metric")
    top: Option[Int] = None,
    @HelpMessage("Output CSV path")
    out: Option[Path] = None
)
object CliOptions {
  implicit val fs2PathArgParser: ArgParser[Path] =
    ArgParser.string.xmap[Path](_.toString, Path(_))

  implicit lazy val parser: Parser[CliOptions] = Parser.derive
  implicit lazy val help: Help[CliOptions] = Help.derive
}

object Cli {
  def parse(args: List[String]): Either[Throwable, CliOptions] =
    CaseApp.parse[CliOptions](args) match {
      case Right((_, remaining)) if remaining.nonEmpty =>
        Left(IncorrectCliException(s"Unrecognized argument: ${remaining.mkString(" ")}"))
      case Right((opts, _)) =>
        Right(opts)
      case Left(err) =>
        Left(IncorrectCliException(err.message))
    }

  case class IncorrectCliException(msg: String) extends Throwable(msg)

  def applyCli(base: ApplicationConfig, cli: CliOptions): ApplicationConfig = {
    val fr0 = base.fileReader
    val out0 = base.output

    base.copy(
      fileReader = fr0.copy(
        lapTimesPath = cli.laps.orElse(fr0.lapTimesPath),
        pitStopsPath = cli.pits.orElse(fr0.pitStopsPath)
      ),
      output = out0.copy(
        count = cli.top.getOrElse(out0.count),
        resultPath = cli.out.getOrElse(out0.resultPath)
      )
    )
  }
}
