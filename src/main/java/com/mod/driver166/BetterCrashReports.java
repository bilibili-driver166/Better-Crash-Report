package com.mod.driver166;

import com.mod.driver166.util.BetterCrashReportsConfig;
import com.mod.driver166.util.BetterCrashReportsDiagnostics;

import net.fabricmc.api.ModInitializer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BetterCrashReports implements ModInitializer {
	public static final String MOD_ID = "better-crash-reports";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BetterCrashReportsConfig.ensureDefaultFile();
		BetterCrashReportsDiagnostics.warmUp();
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		LOGGER.info("Hello Fabric world!");
	}
}