module.exports = {
  dependency: {
    platforms: {
      android: {
        packageImportPath:
          'import com.reactnativebackgroundlivetracking.TrackingPackage;',
        packageInstance: 'new TrackingPackage()',
      },
      ios: null,
    },
  },
};
