# frozen_string_literal: true

Gem::Specification.new do |spec|
  spec.name = "loyalty-rewards-engine"
  spec.version = "1.0.0"
  spec.authors = ["Akshat"]
  spec.summary = "Loyalty Rewards Engine exposed through Graftcode Gateway"
  spec.description = "A plain Ruby loyalty-points engine with four public class " \
                     "methods, hosted through Graftcode Gateway with --runtime ruby."
  spec.license = "MIT"
  spec.files = Dir["lib/**/*.rb"]
  spec.require_paths = ["lib"]
  spec.required_ruby_version = ">= 3.2.0"
end
