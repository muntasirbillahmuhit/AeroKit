import React from 'react';
import { AeroProvider, useAero } from './state/AeroContext';
import { AppShell } from './components/AppShell';
import { HomeScreen } from './components/screens/HomeScreen';
import { ExploreScreen } from './components/screens/ExploreScreen';
import { FavoritesScreen } from './components/screens/FavoritesScreen';
import { HistoryScreen } from './components/screens/HistoryScreen';
import { CategoryToolsScreen } from './components/screens/CategoryToolsScreen';
import { SettingsScreen, SettingsSubScreen } from './components/screens/SettingsScreen';
import {
  AgeCalculatorTool,
  BasicCalculatorTool,
  PercentageCalculatorTool,
  ScientificCalculatorTool,
} from './components/tools/CalculatorTools';
import { ConverterTool } from './components/tools/ConverterTool';
import {
  CaseConverterTool,
  QuickNotesTool,
  TextCleanerTool,
  WordCounterTool,
} from './components/tools/TextTools';
import {
  ColorPickerTool,
  ImageCompressorTool,
  ImageCropperTool,
  ImageResizerTool,
} from './components/tools/ImageTools';
import {
  ImagesToPdfTool,
  MergePdfTool,
  RotatePdfTool,
  SplitPdfTool,
} from './components/tools/PdfTools';
import {
  DnsLookupTool,
  IpInfoTool,
  NetworkReportTool,
  PingTestTool,
  SpeedTestTool,
  WifiAnalyzerTool,
} from './components/tools/NetworkTools';
import {
  CalendarTool,
  CountdownTimerTool,
  DailyTasksTool,
  PomodoroTimerTool,
  StopwatchTool,
  WeatherTool,
  WorldClockTool,
} from './components/tools/ProductivityTools';
import {
  AltimeterTool,
  BubbleLevelTool,
  CompassTool,
  FlashlightTool,
  LightMeterTool,
  MagnetometerTool,
  SoundMeterTool,
  VibrationMeterTool,
} from './components/tools/SensorTools';
import {
  Base64EncoderTool,
  JsonFormatterTool,
  PasswordGeneratorTool,
  QrGeneratorTool,
  QrScannerTool,
  TimestampConverterTool,
  UuidGeneratorTool,
} from './components/tools/DeveloperTools';
import {
  BatteryMonitorTool,
  ClearCacheTool,
  DeviceInfoTool,
  SensorTesterTool,
  StorageAnalyzerTool,
} from './components/tools/SystemTools';
import { AeroEmptyState } from './components/AeroUI';
import { Wrench } from 'lucide-react';

function ToolRouter({ toolId, initialTab }: { toolId: string; initialTab?: string }) {
  const { navigateTab } = useAero();
  switch (toolId) {
    // Calculators
    case 'basic_calculator': return <BasicCalculatorTool />;
    case 'scientific_calculator': return <ScientificCalculatorTool />;
    case 'percentage_calculator': return <PercentageCalculatorTool />;
    case 'age_calculator': return <AgeCalculatorTool />;

    // Converters
    case 'length_converter':
    case 'weight_converter':
    case 'temperature_converter':
    case 'currency_converter':
      return <ConverterTool key={toolId} toolId={toolId} initialTab={initialTab} />;

    // Text
    case 'word_counter': return <WordCounterTool />;
    case 'case_converter': return <CaseConverterTool />;
    case 'text_cleaner': return <TextCleanerTool />;
    case 'quick_notes': return <QuickNotesTool />;

    // Image
    case 'image_compressor': return <ImageCompressorTool />;
    case 'image_resizer': return <ImageResizerTool />;
    case 'image_cropper': return <ImageCropperTool />;
    case 'color_picker': return <ColorPickerTool />;

    // PDF
    case 'merge_pdf': return <MergePdfTool />;
    case 'split_pdf': return <SplitPdfTool />;
    case 'images_to_pdf': return <ImagesToPdfTool />;
    case 'rotate_pdf': return <RotatePdfTool />;

    // Network
    case 'wifi_analyzer': return <WifiAnalyzerTool />;
    case 'speed_test': return <SpeedTestTool />;
    case 'ping_test': return <PingTestTool />;
    case 'dns_lookup': return <DnsLookupTool />;
    case 'ip_info': return <IpInfoTool />;
    case 'network_report': return <NetworkReportTool />;

    // Productivity
    case 'clock': return <WorldClockTool />;
    case 'weather': return <WeatherTool />;
    case 'stopwatch': return <StopwatchTool />;
    case 'countdown_timer': return <CountdownTimerTool />;
    case 'pomodoro_timer': return <PomodoroTimerTool />;
    case 'calendar': return <CalendarTool />;
    case 'daily_tasks': return <DailyTasksTool />;

    // Sensors
    case 'compass': return <CompassTool />;
    case 'bubble_level': return <BubbleLevelTool />;
    case 'sound_meter': return <SoundMeterTool />;
    case 'light_meter': return <LightMeterTool />;
    case 'magnetometer': return <MagnetometerTool />;
    case 'altimeter': return <AltimeterTool />;
    case 'flashlight': return <FlashlightTool />;

    // Developer
    case 'json_formatter': return <JsonFormatterTool />;
    case 'qr_generator': return <QrGeneratorTool />;
    case 'qr_scanner': return <QrScannerTool />;
    case 'password_generator': return <PasswordGeneratorTool />;
    case 'uuid_generator': return <UuidGeneratorTool />;
    case 'timestamp_converter': return <TimestampConverterTool />;
    case 'base64_encoder': return <Base64EncoderTool />;
    case 'haptic_tester': return <VibrationMeterTool />;

    // System
    case 'device_info': return <DeviceInfoTool />;
    case 'battery_monitor': return <BatteryMonitorTool />;
    case 'storage_analyzer': return <StorageAnalyzerTool />;
    case 'clear_cache': return <ClearCacheTool />;
    case 'sensor_tester': return <SensorTesterTool />;

    default:
      return (
        <AeroEmptyState
          icon={<Wrench className="h-5 w-5" />}
          title="Tool not found"
          message={`Unknown utility ID: ${toolId}`}
          actionLabel="Back to Home"
          onAction={() => navigateTab('home')}
        />
      );
  }
}

function AeroRouter() {
  const { view } = useAero();

  let content: React.ReactNode;
  if (view.kind === 'tab') {
    switch (view.tab) {
      case 'home': content = <HomeScreen />; break;
      case 'explore': content = <ExploreScreen />; break;
      case 'favorites': content = <FavoritesScreen />; break;
      case 'history': content = <HistoryScreen />; break;
      case 'settings': content = <SettingsScreen />; break;
    }
  } else if (view.kind === 'category') {
    content = <CategoryToolsScreen categoryId={view.categoryId} />;
  } else if (view.kind === 'settings-sub') {
    content = <SettingsSubScreen section={view.section} />;
  } else {
    content = <ToolRouter toolId={view.toolId} initialTab={view.initialTab} />;
  }

  return <AppShell>{content}</AppShell>;
}

export default function App() {
  return (
    <AeroProvider>
      <AeroRouter />
    </AeroProvider>
  );
}
