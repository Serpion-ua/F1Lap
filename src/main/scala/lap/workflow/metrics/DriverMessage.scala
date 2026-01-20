package lap.workflow.metrics

import lap.domain.{DriverId, DriverLaps, PitStop}

sealed trait DriverMessage {
  def driver: DriverId
}

final case class PitMsg(ps: PitStop) extends DriverMessage { val driver: DriverId = ps.driver }
final case class LapsMsg(dl: DriverLaps) extends DriverMessage { val driver: DriverId = dl.driver }
