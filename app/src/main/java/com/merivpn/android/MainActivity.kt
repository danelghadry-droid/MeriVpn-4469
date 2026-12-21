@Composable
private fun MainDashboard(
    prefs: UserPrefs,
    phase: ConnPhase,
    countdownSec: Int,
    activeSec: Int,
    isRefreshing: Boolean,
    cardFill: Color,
    cardStroke: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    statusColor: Color,
    pulse: Float,
    arcStart: Float,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenServers: () -> Unit,
    onTogglePower: () -> Unit
) {
    val context = LocalContext.current
    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(cardFill)
                            .border(1.dp, cardStroke, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_meri_shield),
                            contentDescription = "Shield",
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "MeriVpn",
                            color = inkPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                        Text(
                            localize(prefs.language, "subtitle"),
                            color = inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    color = goldAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Default.Refresh, null, tint = inkPrimary)
                            }
                        }
                    }
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "MeriVpn")
                            }
                            context.startActivity(Intent.createChooser(share, null))
                        }) {
                            Icon(Icons.Default.Share, null, tint = inkPrimary)
                        }
                    }
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, null, tint = inkPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = when (phase) {
                    ConnPhase.IDLE -> localize(prefs.language, "ready")
                    ConnPhase.CONNECTING -> localize(prefs.language, "connecting")
                    ConnPhase.CONNECTED -> localize(prefs.language, "connected")
                },
                color = if (isConnected) Color.White else inkPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp
            )

            Spacer(Modifier.height(4.dp))

            val topClock = if (isConnecting) {
                "00:00:${countdownSec.toString().padStart(2, '0')}"
            } else {
                "00:00:00"
            }
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = topClock,
                    color = if (isConnected) Color(0xFF34D399) else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }

        // دکمه روشن/خاموش کوچک‌شده در مرکز کرهٔ زمین
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-18).dp)
                    .size(124.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePower),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(pulse)
                ) {
                    drawCircle(
                        color = statusColor.copy(alpha = if (isConnecting) 0.22f else 0.10f),
                        radius = size.minDimension / 2f
                    )
                    drawArc(
                        color = statusColor,
                        startAngle = arcStart,
                        sweepAngle = if (isConnecting) 135f else 80f,
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Surface(
                    color = Color(0xFF1A110A).copy(alpha = if (isConnected) 0.45f else 0.62f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.9f)),
                    modifier = Modifier.size(92.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_meri_shield),
                            contentDescription = "Power",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke
                ),
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            null,
                            tint = inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            localize(prefs.language, "conn_time"),
                            color = inkSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        formatClock(activeSec),
                        color = if (isConnected) Color(0xFF10B981) else inkPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val path = Path()
                        val amp = if (isConnected) 8f else 2f
                        for (i in 0..24) {
                            val x = (i / 24f) * size.width
                            val y = size.height / 2f + sin(i * 0.55f) * amp
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path,
                            statusColor.copy(alpha = 0.88f),
                            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke
                ),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenServers)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(prefs.flag, fontSize = 22.sp)
                        Icon(
                            Icons.Default.CheckCircle,
                            null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        localize(prefs.language, "active_server"),
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        prefs.serverLabel,
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        "ID: ${prefs.serverCode}",
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
