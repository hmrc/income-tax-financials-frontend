/*
 * Copyright 2017 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.claimToAdjustPoa

import controllers.ControllerISpecHelper
import enums.{MTDIndividual, MTDSupportingAgent, MTDUserRole}
import testConstants.BaseIntegrationTestConstants.*
import helpers.FinancialDetailsStub
import models.claimToAdjustPoa.{OtherIncomeLower, PoaAmendmentData}
import services.PaymentOnAccountSessionService
import testConstants.FinancialDetailsIntegrationTestConstants.*
import play.api.http.Status.*
import play.api.test.Helpers.{await, defaultAwaitTimeout}
import helpers.GetInsourceDetailsStub
import helpers.servicemocks.ITSAStatusDetailsStub._
import models.incomeSourceDetails.TaxYear
import models.itsaStatus.ITSAStatus
import play.api.libs.json.*

class AmendablePoaControllerISpec extends ControllerISpecHelper {

  private val testTaxYear = 2024
  val sessionService: PaymentOnAccountSessionService = app.injector.instanceOf[PaymentOnAccountSessionService]

  def getPath(mtdUserRole: MTDUserRole): String = {
    val pathStart = if(mtdUserRole == MTDIndividual) "" else "/agents"
    pathStart + "/adjust-poa/start"
  }

  val chargeHistoryNotFoundJson: JsValue = Json.parse(
    s"""
       |{
       |  "code": "NOT_FOUND",
       |  "reason": "No charge history found for document ID: ABCD1234"
       |}
       |""".stripMargin
  )

  mtdAllRoles.foreach { mtdUserRole =>
    val path = getPath(mtdUserRole)
    val additionalCookies = getAdditionalCookies(mtdUserRole)
    s"GET $path" when {
      s"a user is a $mtdUserRole" that {
        "is authenticated, with a valid enrolment" should {
          if (mtdUserRole == MTDSupportingAgent) {
            testSupportingAgentAccessDenied(path, additionalCookies)
          } else {
            s"render the Adjusting your payments on account page" when {
              "there is no active session" in {
                stubAuthorised(mtdUserRole)
                stubGetITSAStatusFutureYearsSinceStart(Map(TaxYear.forYearEnd(2021) -> ITSAStatus.Voluntary))
                GetInsourceDetailsStub.stubGetIncomeSourceDetailsResponse(testMtditid)(
                  OK, propertyOnlyResponseWithMigrationData(testTaxYear - 1, Some(testTaxYear.toString))
                )
                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 1}-04-06", s"$testTaxYear-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )
                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 2}-04-06", s"${testTaxYear - 1}-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )

                FinancialDetailsStub.stubChargeHistoryResponse(testNino, "ABCD1234")(NOT_FOUND, chargeHistoryNotFoundJson)

                val result = buildGETMTDClient(path, additionalCookies).futureValue
                result should have(
                  httpStatus(OK)
                )
              }
              "there is an active session and journeyCompleted = false" in {
                stubAuthorised(mtdUserRole)
                stubGetITSAStatusFutureYearsSinceStart(Map(TaxYear.forYearEnd(2021) -> ITSAStatus.Voluntary))

                GetInsourceDetailsStub.stubGetIncomeSourceDetailsResponse(testMtditid)(
                  OK, propertyOnlyResponseWithMigrationData(testTaxYear - 1, Some(testTaxYear.toString))
                )

                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 1}-04-06", s"$testTaxYear-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )
                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 2}-04-06", s"${testTaxYear - 1}-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )

                FinancialDetailsStub.stubChargeHistoryResponse(testNino, "ABCD1234")(NOT_FOUND, chargeHistoryNotFoundJson)

                await(sessionService.setMongoData(Some(PoaAmendmentData(
                  poaAdjustmentReason = Some(OtherIncomeLower),
                  newPoaAmount = Some(BigDecimal(3333))
                ))))

                val result = buildGETMTDClient(path, additionalCookies).futureValue
                result should have(
                  httpStatus(OK)
                )
                await(sessionService.getMongo) shouldBe Right(Some(PoaAmendmentData(poaAdjustmentReason = Some(OtherIncomeLower), newPoaAmount = Some(3333))))
              }

              "there is an active session and journeyCompleted = true" in {
                stubAuthorised(mtdUserRole)
                stubGetITSAStatusFutureYearsSinceStart(Map(TaxYear.forYearEnd(2021) -> ITSAStatus.Voluntary))

                GetInsourceDetailsStub.stubGetIncomeSourceDetailsResponse(testMtditid)(
                  OK, propertyOnlyResponseWithMigrationData(testTaxYear - 1, Some(testTaxYear.toString))
                )

                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 1}-04-06", s"$testTaxYear-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )
                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 2}-04-06", s"${testTaxYear - 1}-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )

                FinancialDetailsStub.stubChargeHistoryResponse(testNino, "ABCD1234")(OK, testChargeHistoryJson("ABCD1234", "chargeRef", 2000))

                await(sessionService.setMongoData(Some(PoaAmendmentData(
                  poaAdjustmentReason = Some(OtherIncomeLower),
                  newPoaAmount = Some(BigDecimal(1111)),
                  journeyCompleted = true
                ))))

                val result = buildGETMTDClient(path, additionalCookies).futureValue
                result should have(
                  httpStatus(OK)
                )
                await(sessionService.getMongo) shouldBe Right(Some(PoaAmendmentData(None, None)))
              }
            }

            s"return $INTERNAL_SERVER_ERROR" when {
              "non-crystallised financial details are found but charge history returned an error response" in {
                stubAuthorised(mtdUserRole)
                stubGetITSAStatusFutureYearsSinceStart(Map(TaxYear.forYearEnd(2021) -> ITSAStatus.Voluntary))

                GetInsourceDetailsStub.stubGetIncomeSourceDetailsResponse(testMtditid)(
                  OK, propertyOnlyResponseWithMigrationData(testTaxYear - 1, Some(testTaxYear.toString))
                )

                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 1}-04-06", s"$testTaxYear-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )
                FinancialDetailsStub.stubGetFinancialDetailsByDateRange(testNino, s"${testTaxYear - 2}-04-06", s"${testTaxYear - 1}-04-05")(
                  OK, testValidFinancialDetailsModelJson(2000, 2000, (testTaxYear - 1).toString, testDate.toString, poaRelevantAmount = Some(2000))
                )

                FinancialDetailsStub.stubChargeHistoryResponse(testNino, "ABCD1234")(INTERNAL_SERVER_ERROR, Json.obj())

                val result = buildGETMTDClient(path, additionalCookies).futureValue

                result should have(
                  httpStatus(INTERNAL_SERVER_ERROR)
                )
              }
            }
          }
        }
        testAuthFailures(path, mtdUserRole)
      }
    }
  }
}
