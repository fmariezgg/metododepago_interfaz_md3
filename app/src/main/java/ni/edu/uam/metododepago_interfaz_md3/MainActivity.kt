package ni.edu.uam.metododepago_interfaz_md3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ni.edu.uam.metododepago_interfaz_md3.ui.theme.Metododepago_interfaz_md3Theme
import java.util.Calendar

/**
 * Modelo de datos que representa un método de pago.
 *
 * @property id Identificador único del método de pago.
 * @property name Nombre descriptivo (ej. Visa, Efectivo).
 * @property details Detalles adicionales (ej. terminación de tarjeta, descripción).
 * @property icon Icono representativo del método.
 * @property balance Saldo disponible para el método. Si es nulo, se considera sin límite (ej. Efectivo).
 */
data class PaymentMethod(
    val id: Int,
    val name: String,
    val details: String,
    val icon: ImageVector,
    var balance: Int? = null
)

/**
 * Actividad principal que hospeda la pantalla de selección de métodos de pago.
 */
class MainActivity : ComponentActivity() {
    /**
     * Punto de entrada de la actividad. Configura el contenido de la UI usando Compose.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Metododepago_interfaz_md3Theme {
                PaymentSelectionScreen()
            }
        }
    }
}

/**
 * Pantalla principal para la selección y gestión de métodos de pago.
 * Maneja el estado de los métodos, validaciones de saldo, y el formulario de nuevas tarjetas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentSelectionScreen() {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // 1. ESTADO DE MÉTODOS Y SALDOS
    val paymentMethods = remember {
        mutableStateListOf(
            PaymentMethod(1, "Efectivo", "Pago en mano", Icons.Filled.Payments, null),
            PaymentMethod(2, "Visa Estudiantil", "**** 1234", Icons.Filled.CreditCard, 500),
            PaymentMethod(3, "Mastercard", "**** 5678", Icons.Filled.CreditCard, 0),
            PaymentMethod(4, "Billetera UAM", "Saldo virtual", Icons.Filled.Wallet, 1250)
        )
    }

    // Estados de UI
    var selectedMethodId by remember { mutableStateOf<Int?>(null) }
    var favoriteMethodId by remember { mutableStateOf<Int?>(null) }
    var amountText by remember { mutableStateOf("") }
    var showSuccessMessage by remember { mutableStateOf<String?>(null) }
    var showNewCardForm by remember { mutableStateOf(false) }
    
    // Estado para eliminación de tarjetas
    var cardToDelete by remember { mutableStateOf<PaymentMethod?>(null) }

    // Estados del Formulario de Nueva Tarjeta
    var cardName by remember { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    var expiryDate by remember { mutableStateOf("") }
    var cvv by remember { mutableStateOf("") }

    val amount = amountText.toIntOrNull() ?: 0

    // Validaciones de Formulario
    val nameRegex = remember { Regex("^[A-Za-záéíóúñÑ\\s]{3,30}$") }
    val isNameValid = nameRegex.matches(cardName)
    
    val cleanCardNumber = cardNumber.replace(" ", "")
    // VALIDACIÓN SIMPLIFICADA: Exactamente 16 dígitos sin validación Luhn
    val isCardNumberValid = cleanCardNumber.length == 16 && cleanCardNumber.all { it.isDigit() }
    
    val isCvvValid = cvv.length in 3..4
    
    val isExpiryValid = remember(expiryDate) {
        if (expiryDate.length == 4) {
            val m = expiryDate.substring(0, 2).toIntOrNull() ?: 0
            val y = expiryDate.substring(2, 4).toIntOrNull() ?: 0
            val curY = Calendar.getInstance().get(Calendar.YEAR) % 100
            val curM = Calendar.getInstance().get(Calendar.MONTH) + 1
            m in 1..12 && (y > curY || (y == curY && m >= curM))
        } else false
    }

    val isFormValid = isNameValid && isCardNumberValid && isCvvValid && isExpiryValid

    val manualCardsCount = paymentMethods.count { it.id > 4 }
    val canAddMoreCards = manualCardsCount < 3

    val scrollState = rememberScrollState()

    // Diálogo de confirmación para eliminar una tarjeta manual
    if (cardToDelete != null) {
        AlertDialog(
            onDismissRequest = { cardToDelete = null },
            title = { Text("Eliminar tarjeta") },
            text = { Text("¿Eliminar tarjeta ${cardToDelete?.name} terminación [${cardToDelete?.details}]?") },
            confirmButton = {
                TextButton(onClick = {
                    val toDelete = cardToDelete!!
                    if (manualCardsCount > 1) {
                        paymentMethods.remove(toDelete)
                        if (selectedMethodId == toDelete.id) selectedMethodId = null
                        if (favoriteMethodId == toDelete.id) favoriteMethodId = null
                        cardToDelete = null
                    } else {
                        cardToDelete = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Debes mantener al menos una tarjeta guardada")
                        }
                    }
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { cardToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Pago Estudiantil", fontWeight = FontWeight.Black) },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(scrollState)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Contador visual de tarjetas guardadas
            Text(
                text = "Tarjetas guardadas: ${manualCardsCount + 2}/5", // Visa + Mastercard + Manuales
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.align(Alignment.End)
            )

            // Campo de entrada para el monto del viaje
            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.length <= 5 && it.all { c -> c.isDigit() }) {
                    amountText = it
                    showSuccessMessage = null
                }},
                label = { Text("Monto a pagar (NIO)") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.AttachMoney, null) },
                suffix = { Text("NIO") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.large,
                isError = amountText.isNotEmpty() && (amount < 10 || amount > 5000),
                supportingText = { if(amountText.isNotEmpty() && (amount < 10 || amount > 5000)) Text("Monto entre 10 y 5,000 NIO") }
            )

            Text("Métodos de Pago", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

            // Lista de métodos de pago disponibles
            LazyColumn(
                modifier = Modifier.heightIn(max = 500.dp), 
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(paymentMethods, key = { _, method -> method.id }) { _, method ->
                    PaymentMethodItem(
                        method = method,
                        isSelected = selectedMethodId == method.id,
                        isFavorite = favoriteMethodId == method.id,
                        isManual = method.id > 4,
                        onSelect = { 
                            if (method.id == 3) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Transacción rechazada. La entidad bancaria no ha autorizado la operación. Por favor, utiliza otro método de pago. (Código: 05 - Do Not Honor)")
                                }
                            } else {
                                selectedMethodId = method.id
                                showNewCardForm = false
                                showSuccessMessage = null
                            }
                        },
                        onFavoriteToggle = { favoriteMethodId = if (favoriteMethodId == method.id) null else method.id },
                        onDelete = { cardToDelete = method }
                    )
                }
            }

            // Opción para desplegar el formulario de nueva tarjeta
            if (canAddMoreCards) {
                OutlinedCard(
                    onClick = { 
                        showNewCardForm = !showNewCardForm
                        if (showNewCardForm) {
                            selectedMethodId = null
                            showSuccessMessage = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, if(showNewCardForm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AddCard, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("➕ Nueva Tarjeta", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                Text(
                    "Has alcanzado el límite de 5 tarjetas guardadas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            // Formulario para ingresar una nueva tarjeta
            AnimatedVisibility(visible = showNewCardForm, enter = expandVertically(), exit = shrinkVertically()) {
                NewCardForm(
                    name = cardName,
                    onName = { cardName = it },
                    isNameValid = isNameValid,
                    number = cardNumber,
                    onNumber = {
                        val digitsOnly = it.replace(" ", "").filter { char -> char.isDigit() }
                        if (digitsOnly.length <= 16) {
                            cardNumber = formatCardNumber(digitsOnly)
                        }
                    },
                    cardNumberError = when {
                        cleanCardNumber.isEmpty() -> null
                        cleanCardNumber.length < 16 -> "Faltan ${16 - cleanCardNumber.length} dígito${if (16 - cleanCardNumber.length != 1) "s" else ""}"
                        cleanCardNumber.length == 16 -> null
                        else -> null
                    },
                    expiry = expiryDate,
                    onExpiry = { if (it.length <= 4) expiryDate = it },
                    isExpiryValid = isExpiryValid,
                    cvv = cvv,
                    onCvv = { if (it.length <= 4) cvv = it },
                    isCvvValid = isCvvValid,
                    isFormValid = isFormValid
                ) {
                    val newId = (paymentMethods.maxOfOrNull { it.id } ?: 4) + 1
                    val newCard = PaymentMethod(newId, cardName, "**** ${cleanCardNumber.takeLast(4)}", Icons.Default.CreditCard, 5000)
                    paymentMethods.add(newCard)
                    selectedMethodId = newId
                    showNewCardForm = false
                    cardName = ""; cardNumber = ""; expiryDate = ""; cvv = ""
                }
            }

            // Muestra mensaje de éxito o confirmación tras el pago
            AnimatedVisibility(visible = showSuccessMessage != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Text(showSuccessMessage ?: "", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }

            // Botón principal para realizar la acción de pago
            Button(
                onClick = {
                    val currentMethod = paymentMethods.find { it.id == selectedMethodId }
                    if (currentMethod != null) {
                        // VALIDACIÓN DE SALDO AL PAGAR
                        if (currentMethod.balance != null && amount > currentMethod.balance!!) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Saldo insuficiente en ${currentMethod.name}. Disponible: C$${currentMethod.balance}")
                            }
                        } else {
                            val isFav = favoriteMethodId == selectedMethodId
                            val idx = paymentMethods.indexOf(currentMethod)
                            
                            if (currentMethod.balance != null) {
                                val newBalance = currentMethod.balance!! - amount
                                paymentMethods[idx] = currentMethod.copy(balance = newBalance)
                                showSuccessMessage = "✅ Pago exitoso: C$$amount pagados con ${currentMethod.name}\n" +
                                                   "💰 Saldo restante: C$$newBalance\n" +
                                                   "⭐ Método favorito: ${if(isFav) "Sí" else "No"}"
                            } else {
                                showSuccessMessage = "✅ Pago exitoso: C$$amount pagados con ${currentMethod.name}\n" +
                                                   "💰 Saldo restante: N/A\n" +
                                                   "⭐ Método favorito: ${if(isFav) "Sí" else "No"}"
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(60.dp).padding(bottom = 16.dp),
                enabled = amount > 0 && selectedMethodId != null && !showNewCardForm,
                shape = MaterialTheme.shapes.large,
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Text("Confirmar y Pagar", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
    }
}

/**
 * Representa un elemento individual en la lista de métodos de pago.
 *
 * @param method Objeto [PaymentMethod] con los datos del método.
 * @param isSelected Indica si el método está actualmente seleccionado para el pago.
 * @param isFavorite Indica si el método está marcado como favorito.
 * @param isManual Indica si es una tarjeta agregada por el usuario (permite eliminación).
 * @param onSelect Callback invocado al tocar el elemento.
 * @param onFavoriteToggle Callback invocado al tocar el icono de favorito.
 * @param onDelete Callback invocado al tocar el icono de eliminar (solo para manuales).
 */
@Composable
fun PaymentMethodItem(
    method: PaymentMethod,
    isSelected: Boolean,
    isFavorite: Boolean,
    isManual: Boolean,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isMastercard = method.id == 3
    val scale by animateFloatAsState(if (isSelected) 1.03f else 1f, label = "scale")
    
    Card(
        modifier = Modifier.fillMaxWidth().scale(scale)
            .alpha(if (isMastercard) 0.6f else 1f)
            .clickable { onSelect() },
        colors = CardDefaults.cardColors(
            containerColor = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                isMastercard -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ),
        border = if (isMastercard) BorderStroke(2.dp, MaterialTheme.colorScheme.error)
                 else if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isMastercard) Icons.Filled.Lock else method.icon, null, tint = if(isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(method.name, fontWeight = FontWeight.Bold)
                Text(method.details, style = MaterialTheme.typography.bodySmall)
                if (method.id == 4) { // Solo Billetera UAM muestra saldo
                    Text("Saldo: C$${method.balance}.00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (isMastercard) {
                    Text("No autorizada", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            
            Row {
                IconButton(onClick = onFavoriteToggle) {
                    Icon(if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline, null, 
                        tint = if(isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline)
                }
                if (isManual) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/**
 * Formulario para capturar los datos de una nueva tarjeta.
 *
 * @param name Nombre del titular.
 * @param onName Callback para actualizar el nombre.
 * @param isNameValid Estado de validación del nombre.
 * @param number Número de la tarjeta (formateado).
 * @param onNumber Callback para actualizar el número.
 * @param cardNumberError Mensaje de error de validación del número (si existe).
 * @param expiry Fecha de expiración (MM/AA).
 * @param onExpiry Callback para actualizar la fecha.
 * @param isExpiryValid Estado de validación de la fecha.
 * @param cvv Código de seguridad.
 * @param onCvv Callback para actualizar el CVV.
 * @param isCvvValid Estado de validación del CVV.
 * @param isFormValid Indica si todos los campos son válidos para permitir el guardado.
 * @param onSave Callback para guardar la tarjeta.
 */
@Composable
fun NewCardForm(
    name: String, onName: (String) -> Unit, isNameValid: Boolean,
    number: String, onNumber: (String) -> Unit, cardNumberError: String?,
    expiry: String, onExpiry: (String) -> Unit, isExpiryValid: Boolean,
    cvv: String, onCvv: (String) -> Unit, isCvvValid: Boolean,
    isFormValid: Boolean, onSave: () -> Unit
) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Detalles de la Tarjeta", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            
            OutlinedTextField(
                value = name, onValueChange = { if(it.all { c -> c.isLetter() || c.isWhitespace() }) onName(it) }, 
                label = { Text("Nombre en la tarjeta") },
                isError = name.isNotEmpty() && !isNameValid,
                supportingText = { if(name.isNotEmpty() && !isNameValid) Text("Solo letras (3-30 caracteres)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            OutlinedTextField(
                value = number, onValueChange = onNumber,
                label = { Text("Número de tarjeta") },
                placeholder = { Text("1234 5678 9012 3456") },
                leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = cardNumberError != null,
                supportingText = { 
                    if (cardNumberError != null) {
                        Text(cardNumberError, color = MaterialTheme.colorScheme.error)
                    } else if (number.replace(" ", "").length == 16) {
                        Text("✓ 16 dígitos válidos", color = MaterialTheme.colorScheme.primary)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = expiry, onValueChange = onExpiry,
                    label = { Text("MM/AA") }, 
                    visualTransformation = ExpiryDateTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = expiry.length == 4 && !isExpiryValid,
                    supportingText = { 
                        if (expiry.length == 4 && !isExpiryValid) {
                            val m = expiry.substring(0, 2).toIntOrNull() ?: 0
                            if (m !in 1..12) Text("Mes inválido") else Text("Tarjeta expirada")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                
                OutlinedTextField(
                    value = cvv, onValueChange = onCvv,
                    label = { Text("CVV") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = cvv.isNotEmpty() && !isCvvValid,
                    supportingText = { if(cvv.isNotEmpty() && !isCvvValid) Text("3-4 dígitos") },
                    modifier = Modifier.weight(1f)
                )
            }
            
            // Botón SIEMPRE visible cuando el form está desplegado
            Button(
                onClick = onSave, 
                enabled = isFormValid, 
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp), 
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Guardar Tarjeta")
            }
        }
    }
}

/**
 * Formatea un número de tarjeta añadiendo un espacio cada 4 dígitos.
 *
 * @param input Cadena de dígitos a formatear.
 * @return Cadena formateada (ej. "1234 5678").
 */
fun formatCardNumber(input: String): String {
    val clean = input.replace(" ", "").take(16)
    val chunks = clean.chunked(4)
    return chunks.joinToString(" ")
}

/**
 * Implementación de [VisualTransformation] para añadir automáticamente una barra "/"
 * en campos de fecha con formato MM/AA.
 */
class ExpiryDateTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        var out = ""
        for (i in text.indices) {
            out += text[i]
            if (i == 1) out += "/"
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = if (offset <= 1) offset else offset + 1
            override fun transformedToOriginal(offset: Int) = if (offset <= 2) offset else offset - 1
        }
        return TransformedText(AnnotatedString(out), offsetMapping)
    }
}

/**
 * Previsualización de la pantalla en modo claro.
 */
@Preview(showBackground = true)
@Composable
fun LightPreview() {
    Metododepago_interfaz_md3Theme(dynamicColor = false) {
        PaymentSelectionScreen()
    }
}
