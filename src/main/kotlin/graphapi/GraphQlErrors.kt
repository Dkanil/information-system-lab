package graphapi

import domain.ActionException
import graphql.GraphQLError
import graphql.GraphqlErrorBuilder
import graphql.schema.DataFetchingEnvironment
import jakarta.persistence.EntityNotFoundException
import org.springframework.dao.ConcurrencyFailureException
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter
import org.springframework.graphql.execution.ErrorType
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.validation.BindException
import java.sql.SQLException
import java.util.logging.Level
import java.util.logging.Logger

class GraphQlErrors : DataFetcherExceptionResolverAdapter() {
  private val errorLogger = Logger.getLogger(GraphQlErrors::class.java.name)

  override fun resolveToSingleError(ex: Throwable, env: DataFetchingEnvironment): GraphQLError {
    val causes = generateSequence(ex) { it.cause }.toList()
    val action = causes.filterIsInstance<ActionException>().firstOrNull()
    val missing = causes.filterIsInstance<EntityNotFoundException>().firstOrNull()
    val binding = causes.filterIsInstance<BindException>().firstOrNull()
    val (code, message) = when {
      action != null -> action.error.type.name to action.message.orEmpty()
      missing != null -> "NOT_FOUND" to (missing.message ?: "Object not found")
      binding != null -> "VALIDATION" to "A required value is missing or has an invalid type or numeric range"
      causes.any { it is SQLException && it.sqlState?.startsWith("22") == true } ->
        "VALIDATION" to "A value cannot be represented by the database. Check text and numeric values."
      causes.any { it is DataAccessResourceFailureException || it is CannotCreateTransactionException ||
        (it is SQLException && (it.sqlState?.startsWith("08") == true || it.sqlState in listOf("57P01", "57P02", "57P03", "53300"))) } ->
        "UNAVAILABLE" to "Service temporarily unavailable"
      causes.any { it is DataIntegrityViolationException || (it is SQLException && it.sqlState?.startsWith("23") == true) } ->
        "CONFLICT" to "The data conflicts with database constraints. Refresh and check related objects."
      causes.any { it is ConcurrencyFailureException || (it is SQLException && it.sqlState?.startsWith("40") == true) } ->
        "CONFLICT" to "The data was changed concurrently. Refresh and retry the operation."
      else -> "INTERNAL" to "Internal server error"
    }
    if (code in listOf("INTERNAL", "UNAVAILABLE")) errorLogger.log(Level.SEVERE, "GraphQL request failed", ex)
    val type = when (code) {
      "VALIDATION" -> ErrorType.BAD_REQUEST
      "NOT_FOUND" -> ErrorType.NOT_FOUND
      "UNAUTHORIZED" -> ErrorType.UNAUTHORIZED
      "FORBIDDEN" -> ErrorType.FORBIDDEN
      else -> ErrorType.INTERNAL_ERROR
    }
    val extensions = mutableMapOf<String, Any>("code" to code)
    binding?.let { extensions["fields"] = it.fieldErrors.associate { field -> field.field to "Invalid value" } }
    return GraphqlErrorBuilder.newError(env).errorType(type).message(message).extensions(extensions).build()
  }
}
