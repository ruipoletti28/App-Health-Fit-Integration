package com.example.helloworld

import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.fitness.Fitness
import com.google.android.gms.fitness.FitnessOptions
import com.google.android.gms.fitness.data.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var stepCount by mutableStateOf(0)
    private var isSimulating by mutableStateOf(false)
    private var healthConnectAvailable by mutableStateOf(false)
    private var healthConnectPermissionsGranted by mutableStateOf(false)
    private var googleFitPermissionsGranted by mutableStateOf(false) // VARIÁVEL ADICIONADA

    // Novas variáveis para agrupamento
    private var stepsToSend = 0
    private var lastSendTime = 0L
    //private val BATCH_SIZE = 10
    private val TIME_INTERVAL = 60000L // 30 segundos

    private val handler = Handler(Looper.getMainLooper())
    private val simulationRunnable = object : Runnable {
        override fun run() {
            if (isSimulating) {
                stepCount++
                stepsToSend++
                Log.d("PASSOS", "Simulado: $stepCount | Para enviar: $stepsToSend")

                // Verificar se deve enviar (60 segundos)
                val currentTime = System.currentTimeMillis()
                if ((currentTime - lastSendTime) > TIME_INTERVAL) {
                    if (stepsToSend > 0 && googleFitPermissionsGranted) {
                        insertStepsToGoogleFit(stepsToSend)
                        stepsToSend = 0
                        lastSendTime = currentTime
                    }
                }

                handler.postDelayed(this, 500)
            }
        }
    }
    companion object {
        private const val PERMISSION_REQUEST_ACTIVITY_RECOGNITION = 100
        private const val GOOGLE_FIT_PERMISSIONS_REQUEST_CODE = 1
    }

    private val fitnessOptions = FitnessOptions.builder()
        .addDataType(DataType.TYPE_STEP_COUNT_DELTA, FitnessOptions.ACCESS_WRITE)
        .addDataType(DataType.TYPE_STEP_COUNT_DELTA, FitnessOptions.ACCESS_READ)
        .build()

    // Health Connect permission launcher
    private val healthConnectPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        healthConnectPermissionsGranted = permissions.all { it.value }
        Log.d("HEALTH_CONNECT", "Permissões concedidas: $healthConnectPermissionsGranted")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager

        // Configurar Google Sign-In
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestIdToken("139062440991-qqrl73a2r84270sprfebafa1j4cubifn.apps.googleusercontent.com")
            .build()

        // Verificar permissões
        checkGoogleFitPermissions()
        checkActivityRecognitionPermission()
        checkHealthConnectAvailability()

        setContent {
            StepCounterScreen(
                stepCount = stepCount,
                isSimulating = isSimulating,
                healthConnectAvailable = healthConnectAvailable,
                healthConnectPermissionsGranted = healthConnectPermissionsGranted,
                googleFitPermissionsGranted = googleFitPermissionsGranted, // ADICIONADO
                onToggleSimulation = { toggleSimulation() },
                onRequestHealthConnectPermissions = { requestHealthConnectPermissions() },
                onRequestGoogleFitPermissions = { checkGoogleFitPermissions() } // ADICIONADO
            )
        }
        // Insere 120 passos para hoje às 12:00
        //insertHistoricalSteps(120, 12, 0)

        // Insere 500 passos para hoje às 15:30
        //insertHistoricalSteps(500, 15, 30)

        // Insere 2000 passos para 24/08/2024 às 10:00
        insertHistoricalSteps(205, 2025, 8, 20, 23, 51)

        insertHistoricalSteps(102, 2025, 8, 21, 22, 47)

        insertHistoricalSteps(3155, 2025, 8, 22, 13,37)

        insertHistoricalSteps(212, 2025, 8, 22, 16, 37)

        insertHistoricalSteps(2122, 2025, 8, 23, 17, 52)

        insertHistoricalSteps(2111, 2025, 8, 23, 21, 55)

        insertHistoricalSteps(2119, 2025, 8, 23, 23, 15)

        insertHistoricalSteps(1102, 2025, 8, 24, 14, 59)

        insertHistoricalSteps(901, 2025, 8, 24, 18, 1)

        insertHistoricalSteps(1011, 2025, 8, 24, 22, 48)

    }

    private fun checkHealthConnectAvailability() {
        // Verificação simplificada - você pode implementar uma verificação real
        // quando resolver as dependências do Health Connect
        healthConnectAvailable = false
        Log.d("HEALTH_CONNECT", "Health Connect disponível: $healthConnectAvailable")
    }

    private fun requestHealthConnectPermissions() {
        if (!healthConnectAvailable) return

        Log.d("HEALTH_CONNECT", "Solicitando permissões do Health Connect")
        // Aqui você implementaria a solicitação real de permissões
        // quando as dependências estiverem corretas
    }

    private fun checkGoogleFitPermissions() {
        try {
            if (!checkGooglePlayServices()) {
                Log.e("FIT", "Google Play Services não disponível")
                showMessage("Google Play Services necessário para sincronização")
                return
            }

            val account = GoogleSignIn.getAccountForExtension(this, fitnessOptions)

            if (account == null) {
                Log.e("FIT", "Conta Google não encontrada")
                showMessage("Faça login com uma conta Google")
                return
            }

            if (!GoogleSignIn.hasPermissions(account, fitnessOptions)) {
                Log.d("FIT", "Solicitando permissões do Google Fit...")
                showMessage("Permissão necessária para salvar seus passos no Google Fit")

                // Dar um pequeno delay para usuário ver a mensagem
                handler.postDelayed({
                    GoogleSignIn.requestPermissions(
                        this,
                        GOOGLE_FIT_PERMISSIONS_REQUEST_CODE,
                        account,
                        fitnessOptions
                    )
                }, 1000)
            } else {
                Log.d("FIT", "Permissões do Google Fit já concedidas!")
                googleFitPermissionsGranted = true // ATUALIZAR ESTADO
            }
        } catch (e: Exception) {
            Log.e("FIT", "Erro ao verificar permissões: ${e.message}")
            showMessage("Erro ao conectar com Google Fit: ${e.message}")
        }
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun checkActivityRecognitionPermission() {
        if (ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACTIVITY_RECOGNITION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.ACTIVITY_RECOGNITION),
                PERMISSION_REQUEST_ACTIVITY_RECOGNITION
            )
        } else {
            startStepSensor()
        }
    }

    private fun startStepSensor() {
        val stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        if (stepSensor != null) {
            sensorManager.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
            Log.d("PASSOS", "Sensor de passos iniciado")
        } else {
            Log.e("PASSOS", "Sensor de passos não disponível")
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isSimulating && event?.sensor?.type == Sensor.TYPE_STEP_DETECTOR) {
            stepCount++
            stepsToSend++
            Log.d("PASSOS", "Real: $stepCount | Para enviar: $stepsToSend")

            // Verificar se deve enviar
            val currentTime = System.currentTimeMillis()
            if ((currentTime - lastSendTime) > TIME_INTERVAL) {
                if (stepsToSend > 0 && googleFitPermissionsGranted) {
                    insertStepsToGoogleFit(stepsToSend)
                    stepsToSend = 0
                    lastSendTime = currentTime
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun toggleSimulation() {
        isSimulating = !isSimulating
        if (isSimulating) {
            startSimulation()
        } else {
            stopSimulation()
        }
    }

    private fun startSimulation() {
        handler.post(simulationRunnable)
    }

    private fun stopSimulation() {
        handler.removeCallbacks(simulationRunnable)

        // Enviar quaisquer passos restantes
        if (stepsToSend > 0 && googleFitPermissionsGranted) {
            insertStepsToGoogleFit(stepsToSend)
            stepsToSend = 0
        }
    }

    private fun checkGooglePlayServices(): Boolean {
        val googleApiAvailability = GoogleApiAvailability.getInstance()
        val resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this)

        return if (resultCode != ConnectionResult.SUCCESS) {
            Log.e("FIT", "Google Play Services não disponível: $resultCode")
            false
        } else {
            Log.d("FIT", "Google Play Services disponível")
            true
        }
    }

    private fun insertStepsToGoogleFit(steps: Int) {
        val stepsTratado = 130
        if (!googleFitPermissionsGranted) {
            Log.d("FIT", "Permissões não concedidas, pulando envio de $stepsTratado passos")
            return
        }

        try {
            val account = GoogleSignIn.getAccountForExtension(this, fitnessOptions)

            if (!GoogleSignIn.hasPermissions(account, fitnessOptions)) {
                Log.e("FIT", "Permissões do Google Fit não concedidas")
                googleFitPermissionsGranted = false
                return
            }

            val endTime = System.currentTimeMillis()
            val startTime = endTime - TimeUnit.SECONDS.toMillis(30)

            val dataSource = DataSource.Builder()
                .setAppPackageName(this.packageName)
                .setDataType(DataType.TYPE_STEP_COUNT_DELTA)
                .setType(DataSource.TYPE_RAW)
                .build()

            val dataPoint = DataPoint.builder(dataSource)
                .setField(Field.FIELD_STEPS, stepsTratado)
                .setTimeInterval(startTime, endTime, TimeUnit.MILLISECONDS)
                .build()

            val dataSet = DataSet.builder(dataSource)
                .add(dataPoint)
                .build()

            Fitness.getHistoryClient(this, account)
                .insertData(dataSet)
                .addOnSuccessListener {
                    Log.i("FIT", "$stepsTratado passos enviados com sucesso para Google Fit")
                }
                .addOnFailureListener { e ->
                    Log.e("FIT", "Erro ao enviar $stepsTratado passos para Google Fit", e)
                }
        } catch (e: Exception) {
            Log.e("FIT", "Erro no insertStepsToGoogleFit: ${e.message}")
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            PERMISSION_REQUEST_ACTIVITY_RECOGNITION -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    startStepSensor()
                } else {
                    Log.e("PASSOS", "Permissão ACTIVITY_RECOGNITION negada")
                    showMessage("Permissão de atividade necessária para sensor de passos")
                }
            }

            GOOGLE_FIT_PERMISSIONS_REQUEST_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    Log.d("FIT", "Permissões do Google Fit concedidas")
                    googleFitPermissionsGranted = true // ATUALIZAR ESTADO
                    showMessage("Google Fit conectado com sucesso!")
                } else {
                    Log.e("FIT", "Permissões do Google Fit negadas")
                    googleFitPermissionsGranted = false // ATUALIZAR ESTADO
                    showMessage("Permissões do Google Fit negadas - os passos não serão sincronizados")
                }
            }
        }
    }

    private fun insertHistoricalSteps(steps: Int, year: Int, month: Int, day: Int, hour: Int, minute: Int, durationMinutes: Int = 78) {
        if (!googleFitPermissionsGranted) {
            return
        }

        try {
            val account = GoogleSignIn.getAccountForExtension(this, fitnessOptions)
            if (!GoogleSignIn.hasPermissions(account, fitnessOptions)) {
                googleFitPermissionsGranted = false
                return
            }

            // Criar timestamp específico
            val calendar = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1) // Janeiro = 0
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val startTime = calendar.timeInMillis
            val endTime = startTime + TimeUnit.MINUTES.toMillis(durationMinutes.toLong())

            val dataSource = DataSource.Builder()
                .setAppPackageName(this.packageName)
                .setDataType(DataType.TYPE_STEP_COUNT_DELTA)
                .setType(DataSource.TYPE_RAW)
                .build()

            val dataPoint = DataPoint.builder(dataSource)
                .setField(Field.FIELD_STEPS, steps)
                .setTimeInterval(startTime, endTime, TimeUnit.MILLISECONDS)
                .build()

            val dataSet = DataSet.builder(dataSource)
                .add(dataPoint)
                .build()

            Fitness.getHistoryClient(this, account)
                .insertData(dataSet)
                .addOnSuccessListener {
                    val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    val timeRange = "${dateFormat.format(Date(startTime))} - ${dateFormat.format(Date(endTime))}"
                    Log.i("FIT", "$steps passos inseridos para $timeRange")
                    showMessage("Dados históricos salvos: $steps passos")
                }
                .addOnFailureListener { e ->
                    Log.e("FIT", "Erro ao inserir dados históricos", e)
                }
            handler.post(simulationRunnable) // Correct: pass the Runnable object
            } catch (e: Exception) {
            Log.e("FIT", "Erro no insertHistoricalSteps: ${e.message}")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == GOOGLE_FIT_PERMISSIONS_REQUEST_CODE) {
            if (resultCode == RESULT_OK) {
                Log.d("FIT", "Permissões do Google Fit concedidas via onActivityResult")
                googleFitPermissionsGranted = true
            } else {
                Log.e("FIT", "Permissões do Google Fit negadas via onActivityResult")
                googleFitPermissionsGranted = false
            }
        }
    }

    private fun showGoogleFitPermissionMessage() {
        Toast.makeText(this, "Permissões do Google Fit são necessárias para sincronizar os passos", Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        sensorManager.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
    }
}



@Composable
fun StepCounterScreen(
    stepCount: Int,
    isSimulating: Boolean,
    healthConnectAvailable: Boolean,
    healthConnectPermissionsGranted: Boolean,
    googleFitPermissionsGranted: Boolean, // PARÂMETRO ADICIONADO
    onToggleSimulation: () -> Unit,
    onRequestHealthConnectPermissions: () -> Unit,
    onRequestGoogleFitPermissions: () -> Unit // PARÂMETRO ADICIONADO
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Passos: $stepCount",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Status do Google Fit
            Text(
                text = "Google Fit: ${if (googleFitPermissionsGranted) "Conectado" else "Não Conectado"}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (googleFitPermissionsGranted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )

            if (!googleFitPermissionsGranted) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRequestGoogleFitPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("Conectar Google Fit")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Status do Health Connect
            if (healthConnectAvailable) {
                Text(
                    text = "Health Connect: ${if (healthConnectPermissionsGranted) "Conectado" else "Não Conectado"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (healthConnectPermissionsGranted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                )

                if (!healthConnectPermissionsGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onRequestHealthConnectPermissions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Conectar Health Connect")
                    }
                }
            } else {
                Text(
                    text = "Health Connect não disponível",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onToggleSimulation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSimulating) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(if (isSimulating) "Parar Simulação" else "Simular Passos")
            }

            if (isSimulating) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Simulando 1 passo por segundo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!googleFitPermissionsGranted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Os passos não estão sendo sincronizados com o Google Fit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun HistoricalDataScreen(
    onInsertHistoricalData: (steps: Int, hour: Int, minute: Int) -> Unit
) {
    var steps by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf("12") }
    var minute by remember { mutableStateOf("0") }

    Column(
        modifier = Modifier
            .padding(16.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Inserir Dados Retroativos",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = steps,
            onValueChange = { steps = it },
            label = { Text("Quantidade de passos") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hour,
                onValueChange = { if (it.length <= 2) hour = it },
                label = { Text("Hora") },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            OutlinedTextField(
                value = minute,
                onValueChange = { if (it.length <= 2) minute = it },
                label = { Text("Minuto") },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val stepsValue = steps.toIntOrNull() ?: 0
                val hourValue = hour.toIntOrNull() ?: 12
                val minuteValue = minute.toIntOrNull() ?: 0

                if (stepsValue > 0) {
                    onInsertHistoricalData(stepsValue, hourValue, minuteValue)
                }
            },
            enabled = steps.isNotEmpty()
        ) {
            Text("Inserir Dados Históricos")
        }
    }
}