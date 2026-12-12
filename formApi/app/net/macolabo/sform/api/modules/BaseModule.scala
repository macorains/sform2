package net.macolabo.sform.api.modules

import com.google.inject.AbstractModule
import net.macolabo.sform2.domain.models.daos.{AuthTokenDAO, AuthTokenDAOImpl, FormColDAO, FormColDAOImpl, FormColSelectDAO, FormColSelectDAOImpl, FormColValidationDAO, FormColValidationDAOImpl, FormDAO, FormDAOImpl, FormTransferTaskConditionDAO, FormTransferTaskConditionDAOImpl, FormTransferTaskDAO, FormTransferTaskDAOImpl, FormTransferTaskSesMailDAO, FormTransferTaskSesMailDAOImpl, FormTransferTaskSalesforceDAO, FormTransferTaskSalesforceDAOImpl, FormTransferTaskSalesforceFieldDAO, FormTransferTaskSalesforceFieldDAOImpl, GroupDAO, GroupDAOImpl, PostdataDAO, PostdataDAOImpl, TransferConfigSalesforceDAO, TransferConfigSalesforceDAOImpl}
import net.macolabo.sform2.domain.services.AuthToken.{AuthTokenService, AuthTokenServiceImpl}
import net.codingwell.scalaguice.ScalaModule


/**
 * The base Guice module.
 */
class BaseModule extends AbstractModule with ScalaModule {

  /**
   * Configures the module.
   */
  override def configure(): Unit = {
    bind[AuthTokenDAO].to[AuthTokenDAOImpl]
    bind[AuthTokenService].to[AuthTokenServiceImpl]
    bind[PostdataDAO].to[PostdataDAOImpl]
    bind[FormDAO].to[FormDAOImpl]
    bind[FormColDAO].to[FormColDAOImpl]
    bind[FormColSelectDAO].to[FormColSelectDAOImpl]
    bind[FormColValidationDAO].to[FormColValidationDAOImpl]
    bind[FormTransferTaskDAO].to[FormTransferTaskDAOImpl]
    bind[FormTransferTaskConditionDAO].to[FormTransferTaskConditionDAOImpl]
    bind[FormTransferTaskSesMailDAO].to[FormTransferTaskSesMailDAOImpl]
    bind[FormTransferTaskSalesforceDAO].to[FormTransferTaskSalesforceDAOImpl]
    bind[FormTransferTaskSalesforceFieldDAO].to[FormTransferTaskSalesforceFieldDAOImpl]
    bind[TransferConfigSalesforceDAO].to[TransferConfigSalesforceDAOImpl]
    bind[GroupDAO].to[GroupDAOImpl]
  }
}
