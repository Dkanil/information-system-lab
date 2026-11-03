package graphapi

import graphql.GraphQLContext
import graphql.execution.CoercedVariables
import graphql.language.Value
import graphql.language.IntValue
import graphql.language.StringValue
import graphql.schema.Coercing
import graphql.schema.CoercingParseLiteralException
import graphql.schema.CoercingParseValueException
import graphql.schema.CoercingSerializeException
import graphql.schema.GraphQLScalarType
import java.math.BigInteger
import java.time.LocalDate
import java.util.Locale

object Scalars {
  private val defaultFloatCoercing = graphql.Scalars.GraphQLFloat.coercing as Coercing<Double, Double>

  val float: GraphQLScalarType = GraphQLScalarType.newScalar(graphql.Scalars.GraphQLFloat)
    .coercing(object : Coercing<Double, Double> {
      override fun serialize(dataFetcherResult: Any, graphQLContext: GraphQLContext, locale: Locale): Double? =
        defaultFloatCoercing.serialize(dataFetcherResult, graphQLContext, locale)

      override fun parseValue(input: Any, graphQLContext: GraphQLContext, locale: Locale): Double? =
        defaultFloatCoercing.parseValue(input, graphQLContext, locale)

      override fun valueToLiteral(input: Any, graphQLContext: GraphQLContext, locale: Locale): Value<*> =
        defaultFloatCoercing.valueToLiteral(input, graphQLContext, locale)

      override fun parseLiteral(input: Value<*>, variables: CoercedVariables, graphQLContext: GraphQLContext, locale: Locale): Double {
        val value = defaultFloatCoercing.parseLiteral(input, variables, graphQLContext, locale)
        if (value == null || !value.isFinite()) {
          throw CoercingParseLiteralException("Expected a finite floating-point number")
        }
        return value
      }
    }).build()

  val long: GraphQLScalarType = GraphQLScalarType.newScalar().name("Long")
    .description("64-bit integer serialized as a decimal string")
    .coercing(object : Coercing<Long, String> {
      override fun serialize(dataFetcherResult: Any, graphQLContext: GraphQLContext, locale: Locale): String = longValue(dataFetcherResult)?.toString()
        ?: throw CoercingSerializeException("Invalid 64-bit integer")
      override fun parseValue(input: Any, graphQLContext: GraphQLContext, locale: Locale): Long = longValue(input)
        ?: throw CoercingParseValueException("Expected a 64-bit integer or decimal string")
      override fun parseLiteral(input: Value<*>, variables: CoercedVariables, graphQLContext: GraphQLContext, locale: Locale): Long {
        val value = when (input) {
          is StringValue -> longValue(input.value)
          is IntValue -> longValue(input.value)
          else -> null
        }
        return value ?: throw CoercingParseLiteralException("Expected a 64-bit integer or decimal string")
      }
    }).build()

  val date: GraphQLScalarType = GraphQLScalarType.newScalar().name("Date")
    .description("ISO-8601 calendar date")
    .coercing(object : Coercing<LocalDate, String> {
      override fun serialize(dataFetcherResult: Any, graphQLContext: GraphQLContext, locale: Locale): String = (dataFetcherResult as? LocalDate)?.toString()
        ?: throw CoercingSerializeException("Expected a calendar date")
      override fun parseValue(input: Any, graphQLContext: GraphQLContext, locale: Locale): LocalDate = try {
        LocalDate.parse(input as? String ?: throw IllegalArgumentException())
      } catch (_: Exception) { throw CoercingParseValueException("Expected YYYY-MM-DD") }
      override fun parseLiteral(input: Value<*>, variables: CoercedVariables, graphQLContext: GraphQLContext, locale: Locale): LocalDate = try {
        LocalDate.parse((input as? StringValue)?.value ?: throw IllegalArgumentException())
      } catch (_: Exception) { throw CoercingParseLiteralException("Expected YYYY-MM-DD") }
    }).build()

  private fun longValue(input: Any): Long? = when (input) {
    is String -> input.takeIf { it.matches(Regex("-?[0-9]+")) }?.toLongOrNull()
    is Long -> input
    is Int -> input.toLong()
    is BigInteger -> input.toString().toLongOrNull()
    else -> null
  }
}
