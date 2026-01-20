package lap

import cats.data.EitherT
import cats.effect._
import cats.syntax.all._
import lap.Cli.IncorrectCliException
import lap.ConfigReaders._
import lap.io.csv.{LapTimes, PitTimes}
import lap.metrics.DefaultMetricsCalculator
import lap.workflow.ShardedPipe._
import lap.workflow.metrics.{LapsMsg, MetricsCalculationPipe, PitMsg}
import lap.workflow.output.ShowInstances._
import lap.workflow.output.TopNCsvWriter
import lap.workflow.sorting.MetricsConsumer._
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger
import pureconfig.ConfigSource
import pureconfig.generic.auto._
import pureconfig.module.catseffect.syntax.CatsEffectConfigSource

object Main extends IOApp {
  implicit val logger: Logger[IO] = Slf4jLogger.getLoggerFromName[IO]("F1LAP")

  private def loadConfig[F[_]: Sync](args: List[String]): F[ApplicationConfig] = {
    for {
      appConfig <- ConfigSource.default.loadF[F, ApplicationConfig]()
      cliOptions <- EitherT.fromEither(Cli.parse(args)).rethrowT
    } yield Cli.applyCli(appConfig, cliOptions)
  }

  def calculateMetrics(config: ApplicationConfig): IO[ExitCode] = {
    val pits =
      new PitTimes[IO](config.fileReader.pitStopsPath, config.fileReader.chunkSize).readFileToStream().map(PitMsg.apply)
    val laps =
      new LapTimes[IO](config.fileReader.lapTimesPath, config.fileReader.chunkSize).readFileToStream().map(LapsMsg.apply)

    val metricsCalculation =
      MetricsCalculationPipe.pipe[IO](DefaultMetricsCalculator).sharded(_.driver, config.workflow.sharding)

    for {
      topResults <- (pits ++ laps) //We MUST send pits data first and lap last
        .through(metricsCalculation)
        .buildTopNResults(config.output.count)

      _ <- logger.info(show"$topResults")
      _ <- TopNCsvWriter.write[IO](config.output.resultPath, topResults)
    } yield ExitCode.Success
  }

  override def run(args: List[String]): IO[ExitCode] = {
    {
      for {
        config <- loadConfig[IO](args)
        res <- calculateMetrics(config)
      } yield res
    }.recoverWith { case IncorrectCliException(msg) =>
      logger.error(s"Failed to parse command line: $msg") >> ExitCode.Error.pure[IO]
    }
  }
}
