package com.suvo.aiko.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.suvo.aiko.pet.PetKind
import com.suvo.aiko.pet.PetLines
import com.suvo.aiko.pet.PetLook
import com.suvo.aiko.pet.PetSim
import com.suvo.aiko.pet.createPetArt
import com.suvo.aiko.pet.drawPet

@Composable
fun AikoPetCard(
    agentWorking: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    var selectedKind by remember { mutableStateOf(PetKind.GEMMY) }
    var selectedPalette by remember { mutableIntStateOf(0) }

    val look = remember(selectedPalette) { PetLook(palette = selectedPalette) }
    val sim = remember(density) {
        PetSim(density).apply {
            greet = true
        }
    }
    val art = remember(selectedKind, look, density) {
        createPetArt(selectedKind, look, density)
    }

    LaunchedEffect(selectedKind, look, art) {
        sim.art?.detach(sim)
        sim.art = art
        sim.lines = PetLines(
            kind = selectedKind,
            petName = look.name(selectedKind),
            axe = look.option(selectedKind) == 0
        )
        art.attach(sim)
        sim.waveHello()
    }

    LaunchedEffect(agentWorking) {
        sim.setAgentWorking(agentWorking)
    }

    LaunchedEffect(sim) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    sim.step(dt)
                    sim.frame++
                }
                lastNanos = now
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Companion: ${selectedKind.displayName} ${selectedKind.emoji}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = selectedKind.tag,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (sim.speechVisible && sim.speechText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = sim.speechText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .onSizeChanged { sz ->
                        sim.boundsW = sz.width.toFloat()
                        sim.boundsH = sz.height.toFloat()
                        if (sim.x < 0f || sim.y < 0f) {
                            sim.x = sz.width * 0.5f
                            sim.y = sz.height * 0.58f
                        }
                    }
                    .clickable { sim.onTap() }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Read sim.frame so Compose redraws on each simulation tick
                    @Suppress("UNUSED_VARIABLE")
                    val tick = sim.frame
                    drawPet(sim, art, particles = true)
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PetKind.drawn.forEach { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = {
                            selectedKind = kind
                            selectedPalette = 0
                        },
                        label = { Text("${kind.emoji} ${kind.displayName}") }
                    )
                }
            }

            val palettes = selectedKind.lookNames
            if (palettes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    palettes.forEachIndexed { idx, name ->
                        FilterChip(
                            selected = selectedPalette == idx,
                            onClick = { selectedPalette = idx },
                            label = { Text(name) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { sim.treat() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("${selectedKind.treatEmoji} Treat")
                }
                OutlinedButton(
                    onClick = { sim.special() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("${selectedKind.specialEmoji} Move")
                }
                OutlinedButton(
                    onClick = { sim.dance() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Dance")
                }
            }
        }
    }
}
