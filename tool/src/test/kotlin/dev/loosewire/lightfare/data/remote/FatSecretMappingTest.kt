package dev.loosewire.lightfare.data.remote

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FatSecretMappingTest {
    private fun json(text: String) = Json.parseToJsonElement(text)

    @Test
    fun aGramServingIsRescaledToPerHundredGrams() {
        val foods = parseSearch(
            json(
                """
                {
                  "foods_search": {
                    "results": {
                      "food": {
                        "food_id": "1234",
                        "food_name": "Peanut Butter",
                        "brand_name": "Skippy",
                        "servings": {
                          "serving": {
                            "serving_description": "1 serving",
                            "metric_serving_amount": "32",
                            "metric_serving_unit": "g",
                            "calories": "190",
                            "protein": "7",
                            "fat": "16",
                            "saturated_fat": "3",
                            "carbohydrate": "8",
                            "fiber": "2",
                            "sugar": "3",
                            "sodium": "150"
                          }
                        }
                      }
                    }
                  }
                }
                """.trimIndent(),
            ),
        ).orEmpty()

        assertEquals(1, foods.size)
        val food = foods.single()
        assertEquals("1234", food.id)
        assertEquals("Peanut Butter", food.name)
        assertEquals("Skippy", food.brand)
        assertEquals(32.0, food.servings.single().grams, 1e-9)
        assertEquals("1 serving", food.servings.single().label)
        assertEquals(593.75, food.per100g.energyKcal!!, 1e-9)
        assertEquals(50.0, food.per100g.fatG!!, 1e-9)
        assertEquals(18.75, food.per100g.netCarbsG!!, 1e-9)
    }

    @Test
    fun aCupServingUsesItsReportedMetricWeight() {
        val food = parseFood(
            json(
                """
                {
                  "food": {
                    "food_id": "99",
                    "food_name": "Rice",
                    "servings": {
                      "serving": {
                        "serving_description": "1 cup",
                        "metric_serving_amount": "120",
                        "metric_serving_unit": "g",
                        "calories": "400",
                        "carbohydrate": "80",
                        "fiber": "2"
                      }
                    }
                  }
                }
                """.trimIndent(),
            ),
        )!!

        assertEquals(120.0, food.servings.single().grams, 1e-9)
        assertEquals(333.3333333333333, food.per100g.energyKcal!!, 1e-6)
        assertEquals(66.66666666666666, food.per100g.carbohydrateG!!, 1e-6)
        assertEquals(65.0, food.per100g.netCarbsG!!, 1e-6)
    }

    @Test
    fun anAbsentNutrientStaysNullAndIsNeverZero() {
        val food = parseFood(
            json(
                """
                {
                  "food": {
                    "food_id": 7,
                    "food_name": "Plain Chicken",
                    "servings": {
                      "serving": {
                        "serving_description": "100 g",
                        "metric_serving_amount": 100,
                        "metric_serving_unit": "g",
                        "calories": 165,
                        "protein": 31
                      }
                    }
                  }
                }
                """.trimIndent(),
            ),
        )!!

        assertNull(food.per100g.vitaminDMcg)
        assertNull(food.per100g.vitaminAMcg)
        assertNull(food.per100g.fibreG)
        assertNull(food.per100g.netCarbsG)
        assertEquals(165.0, food.per100g.energyKcal!!, 1e-9)
    }

    @Test
    fun theOlderFoodsWrapperIsStillRead() {
        val foods = parseSearch(
            json(
                """
                {
                  "foods": {
                    "food": [
                      {
                        "food_id": "1",
                        "food_name": "Apple",
                        "servings": {
                          "serving": {
                            "serving_description": "1 medium",
                            "metric_serving_amount": "182",
                            "metric_serving_unit": "g",
                            "calories": "95"
                          }
                        }
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        ).orEmpty()

        assertEquals("Apple", foods.single().name)
        assertEquals(52.1978021978022, foods.single().per100g.energyKcal!!, 1e-6)
    }

    @Test
    fun aServingWithoutAGramBasisIsDroppedRatherThanGuessed() {
        val foods = parseSearch(
            json(
                """
                {
                  "foods_search": {
                    "results": {
                      "food": {
                        "food_id": "2",
                        "food_name": "Mystery",
                        "servings": {
                          "serving": {
                            "serving_description": "1/2 cup",
                            "measurement_description": "1/2 cup",
                            "calories": "100"
                          }
                        }
                      }
                    }
                  }
                }
                """.trimIndent(),
            ),
        ).orEmpty()

        assertEquals(0, foods.size)
    }

    @Test
    fun barcodesAreNormalisedToGtin13() {
        assertEquals("0012345678905", toGtin13("012345678905"))
        assertEquals("0000012345678", toGtin13("12345678"))
        assertEquals("9012345678901", toGtin13("99012345678901"))
        assertEquals("1234567890123", toGtin13("1234567890123"))
        assertNull(toGtin13("12345"))
        assertNull(toGtin13("not a code"))
    }
}
