# frozen_string_literal: true

# RubyGems consumer for the Loyalty Rewards Engine Graft.
#
# Prerequisites
#   1. The gateway is running locally:  docker compose up   (serves ws://localhost:8080/ws)
#   2. Install the generated Graft gem. Copy the exact `gem install ...` command
#      from Vision → RubyGems (http://localhost:8080/GV), since every gateway gets
#      its own registry URL:
#
#        gem install graft-rubygems-loyalty-rewards-engine -v "<VERSION>" \
#          --source <REGISTRY_URL_FROM_VISION>
#
#      (or run `bundle install` using the Gemfile in this folder)
#   3. Run this script:  ruby consumer.rb
#
# Run the gateway with `--gatewayName` (and `--projectKey` for the portal) and the
# registry URL is the same on every redeploy, so the command never changes.

require "bundler/setup"
require "graft_rubygems_loyalty_rewards_engine"

# Point the generated Graft client at the gateway WebSocket endpoint.
# This MUST be set before the first call.
GraftConfig.host = "ws://localhost:8080/ws"

engine = LoyaltyRewardsEngine

points = engine.earn_points(100.0, "Gold")
tier   = engine.tier_for(12_500)
value  = engine.redeem_value(1_234)
ok     = engine.redeemable(1_000, 100.0) # server method: redeemable?

puts "earn_points(100.0, \"Gold\")  = #{points}"
puts "tier_for(12500)            = #{tier}"
puts "redeem_value(1234)         = #{value}"
puts "redeemable?(1000, 100.0)   = #{ok}"

# Expected output (identical to Vision):
#   earn_points(100.0, "Gold")  = 200
#   tier_for(12500)            = Gold
#   redeem_value(1234)         = 12.34
#   redeemable?(1000, 100.0)   = true
